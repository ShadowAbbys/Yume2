package com.example.macro

import android.app.ActivityManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight silent polling service used while the app is open or within its recent-background
 * window. Never calls startForeground() so no persistent notification is shown; background checks
 * continue via JobScheduler + AlarmManager in MacroBackgroundMonitor.
 */
class MacroMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null
    private var screenReceiverRegistered = false

    private val screenWakeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_SCREEN_ON || action == Intent.ACTION_USER_PRESENT) {
                serviceScope.launch {
                    runCatching { MacroBackgroundMonitor.evaluateAndTriggerMacros(applicationContext) }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenWakeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screenWakeReceiver, filter)
            }
            screenReceiverRegistered = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        MacroBackgroundMonitor.dismissLegacyMonitorNotification(applicationContext)
        startPollingLoop()
        return START_NOT_STICKY
    }

    private fun startPollingLoop() {
        if (pollJob?.isActive == true) return
        pollJob = serviceScope.launch {
            while (isActive) {
                val shouldKeepPolling = runCatching {
                    MacroBackgroundMonitor.evaluateAndTriggerMacros(applicationContext)
                }.getOrDefault(true)
                if (!shouldKeepPolling) {
                    stopSelf()
                    break
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    override fun onDestroy() {
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenWakeReceiver) }
            screenReceiverRegistered = false
        }
        pollJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val POLL_INTERVAL_MS = 700L

        fun syncMonitorState(context: Context, enabledMacroCount: Int) {
            val appContext = context.applicationContext
            MacroBackgroundMonitor.dismissLegacyMonitorNotification(appContext)
            val serviceIntent = Intent(appContext, MacroMonitorService::class.java)

            if (enabledMacroCount <= 0 || !MacroPermissionHelper.hasUsageStatsPermission(appContext)) {
                runCatching { appContext.stopService(serviceIntent) }
                MacroBackgroundMonitor.cancelBackgroundSchedules(appContext)
                return
            }

            MacroBackgroundMonitor.ensureJobScheduled(appContext)
            MacroBackgroundMonitor.scheduleNextAlarm(appContext)

            if (isAppInForegroundOrVisible(appContext)) {
                runCatching { appContext.startService(serviceIntent) }
            }
        }

        private fun isAppInForegroundOrVisible(context: Context): Boolean {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            val myPid = Process.myPid()
            val processes = am.runningAppProcesses ?: return false
            return processes.any {
                it.pid == myPid &&
                    it.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
            }
        }
    }
}
