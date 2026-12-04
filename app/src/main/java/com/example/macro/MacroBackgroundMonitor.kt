package com.example.macro

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import com.example.data.local.AiMacroEntity
import com.example.data.local.NexoDatabase
import com.example.data.preferences.ApiConfigStore
import com.example.data.remote.AiChatService
import com.example.data.repository.ChatRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Evaluates app-launch transitions via UsageStatsManager and dispatches macro notifications
 * rapidly without keeping any permanent foreground-service notification in the shade.
 */
object MacroBackgroundMonitor {

    const val MONITOR_NOTIFICATION_ID = 4201
    const val JOB_ID_MACRO_CHECK = 4202
    const val ALARM_REQUEST_CODE = 4203
    const val ACTION_CHECK_MACROS = "com.example.action.CHECK_MACROS"

    private const val PREFS_NAME = "yumechat_macro_monitor"
    private const val KEY_LAST_TS = "last_event_ts"
    private const val KEY_LAST_PKG = "last_foreground_pkg"
    private const val MAX_LOOKBACK_MS = 5 * 60_000L
    private const val JOB_MIN_LATENCY_MS = 2_500L
    private const val JOB_MAX_DELAY_MS = 6_000L
    private const val ALARM_ACTIVE_SCREEN_MS = 5_500L
    private const val ALARM_ACTIVE_WINDOW_MS = 3_500L
    private const val ALARM_IDLE_SCREEN_MS = 40_000L

    private val evalMutex = Mutex()

    fun dismissLegacyMonitorNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext).cancel(MONITOR_NOTIFICATION_ID)
        }
    }

    suspend fun evaluateAndTriggerMacros(context: Context): Boolean {
        val appContext = context.applicationContext
        var repositoryRef: ChatRepository? = null
        val toTrigger: List<AiMacroEntity> = evalMutex.withLock {
            val database = NexoDatabase.getInstance(appContext)
            val repository = ChatRepository(
                chatDao = database.chatDao(),
                configStore = ApiConfigStore(appContext),
                aiChatService = AiChatService()
            )
            repositoryRef = repository

            val enabledMacros = repository.getEnabledMacros()
            if (enabledMacros.isEmpty() || !MacroPermissionHelper.hasUsageStatsPermission(appContext)) {
                return false
            }

            val usageStatsManager = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return true

            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val savedLastTs = prefs.getLong(KEY_LAST_TS, 0L)
            var currentLastPkg = prefs.getString(KEY_LAST_PKG, null)

            val effectiveLastTs = if (savedLastTs <= 0L) now - 4_000L else savedLastTs
            val windowStart = (effectiveLastTs - 1_500L).coerceAtLeast(now - MAX_LOOKBACK_MS)
            val events = usageStatsManager.queryEvents(windowStart, now) ?: return true

            val transitions = mutableListOf<Pair<String, Long>>()
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isForegroundEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (isForegroundEvent &&
                    event.timeStamp > effectiveLastTs &&
                    !event.packageName.isNullOrBlank()
                ) {
                    transitions.add(event.packageName to event.timeStamp)
                }
            }

            transitions.sortBy { it.second }

            var newestTs = effectiveLastTs
            val selectedMacros = linkedMapOf<Long, AiMacroEntity>()

            for ((pkg, ts) in transitions) {
                if (ts > newestTs) {
                    newestTs = ts
                }
                if (pkg == currentLastPkg) continue
                currentLastPkg = pkg

                if (pkg.equals(appContext.packageName, ignoreCase = true)) continue

                val matchingMacros = enabledMacros.filter {
                    it.targetPackage.equals(pkg, ignoreCase = true)
                }
                for (macro in matchingMacros) {
                    val cooldownMs = macro.cooldownMinutes.coerceAtLeast(1) * 60_000L
                    if (now - macro.lastTriggeredAt >= cooldownMs && !selectedMacros.containsKey(macro.id)) {
                        selectedMacros[macro.id] = macro
                    }
                }
            }

            // Persist the cursor immediately before network AI calls so subsequent fast checks never wait or re-read old events.
            prefs.edit()
                .putLong(KEY_LAST_TS, newestTs)
                .putString(KEY_LAST_PKG, currentLastPkg)
                .apply()

            selectedMacros.values.toList()
        }

        val repo = repositoryRef ?: return false
        if (toTrigger.isNotEmpty()) {
            coroutineScope {
                toTrigger.map { macro ->
                    async(Dispatchers.IO) {
                        runCatching { repo.executeMacroTrigger(appContext, macro) }
                    }
                }.awaitAll()
            }
        }
        return true
    }

    fun ensureJobScheduled(context: Context) {
        val appContext = context.applicationContext
        val scheduler = appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        val existing = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            scheduler.getPendingJob(JOB_ID_MACRO_CHECK)
        } else {
            scheduler.allPendingJobs.firstOrNull { it.id == JOB_ID_MACRO_CHECK }
        }
        if (existing != null) return
        scheduleNextJob(appContext)
    }

    fun scheduleNextJob(context: Context) {
        val appContext = context.applicationContext
        val scheduler = appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        val jobInfo = JobInfo.Builder(
            JOB_ID_MACRO_CHECK,
            ComponentName(appContext, MacroCheckJobService::class.java)
        )
            .setMinimumLatency(JOB_MIN_LATENCY_MS)
            .setOverrideDeadline(JOB_MAX_DELAY_MS)
            .setPersisted(true)
            .build()
        runCatching { scheduler.schedule(jobInfo) }
    }

    fun scheduleNextAlarm(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isScreenActive = powerManager?.isInteractive ?: true
        val pendingIntent = buildAlarmPendingIntent(appContext)
        val now = System.currentTimeMillis()

        runCatching {
            alarmManager.cancel(pendingIntent)
            if (isScreenActive) {
                val triggerAt = now + ALARM_ACTIVE_SCREEN_MS
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                } else {
                    alarmManager.setWindow(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        ALARM_ACTIVE_WINDOW_MS,
                        pendingIntent
                    )
                }
            } else {
                val triggerAt = now + ALARM_IDLE_SCREEN_MS
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                } else {
                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                }
            }
        }
    }

    fun cancelBackgroundSchedules(context: Context) {
        val appContext = context.applicationContext
        val scheduler = appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
        runCatching { scheduler?.cancel(JOB_ID_MACRO_CHECK) }

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        runCatching { alarmManager?.cancel(buildAlarmPendingIntent(appContext)) }
    }

    private fun buildAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MacroAlarmReceiver::class.java).apply {
            action = ACTION_CHECK_MACROS
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class MacroCheckJobService : JobService() {

    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var runningJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        MacroBackgroundMonitor.dismissLegacyMonitorNotification(applicationContext)
        runningJob = jobScope.launch {
            val shouldContinue = runCatching {
                MacroBackgroundMonitor.evaluateAndTriggerMacros(applicationContext)
            }.getOrDefault(false)

            if (shouldContinue) {
                MacroBackgroundMonitor.scheduleNextJob(applicationContext)
                MacroBackgroundMonitor.scheduleNextAlarm(applicationContext)
            } else {
                MacroBackgroundMonitor.cancelBackgroundSchedules(applicationContext)
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        runningJob?.cancel()
        return true
    }

    override fun onDestroy() {
        jobScope.cancel()
        super.onDestroy()
    }
}

class MacroAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != MacroBackgroundMonitor.ACTION_CHECK_MACROS) return
        val appContext = context.applicationContext
        MacroBackgroundMonitor.dismissLegacyMonitorNotification(appContext)

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val shouldContinue = runCatching {
                    MacroBackgroundMonitor.evaluateAndTriggerMacros(appContext)
                }.getOrDefault(false)

                if (shouldContinue) {
                    MacroBackgroundMonitor.scheduleNextAlarm(appContext)
                    MacroBackgroundMonitor.ensureJobScheduled(appContext)
                } else {
                    MacroBackgroundMonitor.cancelBackgroundSchedules(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
