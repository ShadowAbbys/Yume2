package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.BuildConfig
import com.example.data.local.NexoDatabase
import com.example.data.preferences.ApiConfigStore
import com.example.macro.MacroMonitorService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Ensures app updates (ACTION_MY_PACKAGE_REPLACED) and device reboots (ACTION_BOOT_COMPLETED)
 * preserve user data cleanly, execute any pending Room migrations, and re-arm active reminders/macros.
 */
class AppLifecycleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_BOOT_COMPLETED
        ) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // Touch Room DB so any schema migration executes safely after update.
                val database = NexoDatabase.getInstance(appContext)
                val dao = database.chatDao()
                dao.getAiProfileCount()

                // Record updated version without overwriting any existing user preferences.
                val configStore = ApiConfigStore(appContext)
                val currentConfig = configStore.configFlow.first()
                if (currentConfig.lastKnownVersionCode != BuildConfig.VERSION_CODE ||
                    currentConfig.lastKnownVersionName != BuildConfig.VERSION_NAME
                ) {
                    configStore.recordCurrentAppVersion(
                        versionCode = BuildConfig.VERSION_CODE,
                        versionName = BuildConfig.VERSION_NAME
                    )
                }

                // Re-arm reminder notifications and macro monitor service.
                ChatReminderManager.syncFromPreferences(appContext)
                val enabledMacroCount = dao.getEnabledMacros().size
                MacroMonitorService.syncMonitorState(appContext, enabledMacroCount)
            } catch (_: Exception) {
                // Keep receiver resilient on background lifecycle events.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
