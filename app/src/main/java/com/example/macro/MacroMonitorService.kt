package com.example.macro

import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.data.local.NexoDatabase
import com.example.data.preferences.ApiConfigStore
import com.example.data.remote.AiChatService
import com.example.data.repository.ChatRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MacroMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null
    private var lastEventTimestamp: Long = System.currentTimeMillis()
    private var lastForegroundPackage: String? = null

    private lateinit var repository: ChatRepository

    override fun onCreate() {
        super.onCreate()
        val database = NexoDatabase.getInstance(applicationContext)
        val configStore = ApiConfigStore(applicationContext)
        val aiChatService = AiChatService()
        repository = ChatRepository(
            chatDao = database.chatDao(),
            configStore = configStore,
            aiChatService = aiChatService
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startMonitoringForeground()
        startPollingLoop()
        return START_STICKY
    }

    private fun startMonitoringForeground() {
        val notification = MacroNotificationHelper.buildMonitorNotification(
            context = applicationContext,
            activeCount = 1
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                MONITOR_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(MONITOR_NOTIFICATION_ID, notification)
        }
    }

    private fun startPollingLoop() {
        if (pollJob?.isActive == true) return
        lastEventTimestamp = System.currentTimeMillis()
        pollJob = serviceScope.launch {
            while (isActive) {
                runCatching { checkForegroundAppTransitions() }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun checkForegroundAppTransitions() {
        val enabledMacros = repository.getEnabledMacros()
        if (enabledMacros.isEmpty() || !MacroPermissionHelper.hasUsageStatsPermission(applicationContext)) {
            stopSelf()
            return
        }

        val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return

        val now = System.currentTimeMillis()
        val windowStart = (lastEventTimestamp - 2_000L).coerceAtLeast(now - 30_000L)
        val events = usageStatsManager.queryEvents(windowStart, now) ?: return

        val event = UsageEvents.Event()
        var newestPkg: String? = null
        var newestTs = lastEventTimestamp

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val isForegroundEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            if (isForegroundEvent && event.timeStamp > newestTs && !event.packageName.isNullOrBlank()) {
                newestTs = event.timeStamp
                newestPkg = event.packageName
            }
        }

        if (newestPkg != null) {
            lastEventTimestamp = newestTs
            if (newestPkg != lastForegroundPackage) {
                lastForegroundPackage = newestPkg
                if (newestPkg != applicationContext.packageName) {
                    val matchingMacros = enabledMacros.filter {
                        it.targetPackage.equals(newestPkg, ignoreCase = true)
                    }
                    for (macro in matchingMacros) {
                        val cooldownMs = macro.cooldownMinutes.coerceAtLeast(1) * 60_000L
                        if (now - macro.lastTriggeredAt >= cooldownMs) {
                            repository.executeMacroTrigger(applicationContext, macro)
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        pollJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val MONITOR_NOTIFICATION_ID = 4201
        private const val POLL_INTERVAL_MS = 2_500L

        fun syncMonitorState(context: Context, enabledMacroCount: Int) {
            val appContext = context.applicationContext
            if (enabledMacroCount > 0 && MacroPermissionHelper.hasUsageStatsPermission(appContext)) {
                val intent = Intent(appContext, MacroMonitorService::class.java)
                runCatching {
                    ContextCompat.startForegroundService(appContext, intent)
                }
            } else {
                val intent = Intent(appContext, MacroMonitorService::class.java)
                runCatching { appContext.stopService(intent) }
            }
        }
    }
}
