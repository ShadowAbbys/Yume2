package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.data.local.NexoDatabase
import com.example.data.local.RelationshipStatsLogic
import com.example.data.preferences.ApiConfig
import com.example.data.preferences.ApiConfigStore
import com.example.data.repository.DefaultAiProfiles
import com.example.macro.MacroPermissionHelper
import com.example.util.LocalePreferenceHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

object ChatReminderManager {

    const val CHANNEL_CHAT_REMINDERS = "yumechat_chat_reminders"
    const val ACTION_FIRE_CHAT_REMINDER = "com.example.action.FIRE_CHAT_REMINDER"
    private const val ALARM_REQUEST_CODE = 7301
    private const val NOTIFICATION_ID = 7302

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val localized = LocalePreferenceHelper.wrapContext(context.applicationContext)
        val manager = localized.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val channel = NotificationChannel(
            CHANNEL_CHAT_REMINDERS,
            localized.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = localized.getString(R.string.reminder_channel_desc)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun scheduleReminderAfterDelay(context: Context, delayMillis: Long) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val safeDelay = delayMillis.coerceAtLeast(60_000L)
        val triggerAtMillis = System.currentTimeMillis() + safeDelay
        val pendingIntent = buildAlarmPendingIntent(appContext)

        alarmManager.cancel(pendingIntent)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } else {
            alarmManager.set(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    fun scheduleReminderInHours(context: Context, intervalHours: Int) {
        val safeHours = if (intervalHours in ApiConfig.REMINDER_INTERVAL_OPTIONS) {
            intervalHours
        } else {
            ApiConfig.DEFAULT_REMINDER_INTERVAL_HOURS
        }
        scheduleReminderAfterDelay(context, safeHours * 3_600_000L)
    }

    fun cancelReminder(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildAlarmPendingIntent(appContext))
    }

    fun syncReminder(
        context: Context,
        enabled: Boolean,
        intervalHours: Int,
        lastUserActivityAt: Long
    ) {
        if (!enabled || !MacroPermissionHelper.hasNotificationPermission(context)) {
            cancelReminder(context)
            return
        }
        val intervalMs = intervalHours.coerceAtLeast(1) * 3_600_000L
        val now = System.currentTimeMillis()
        val delayMs = if (lastUserActivityAt > 0L) {
            val targetAt = lastUserActivityAt + intervalMs
            if (targetAt > now + 60_000L) {
                targetAt - now
            } else {
                // If an update or reboot happened past the due window, deliver gently shortly after.
                60_000L
            }
        } else {
            intervalMs
        }
        scheduleReminderAfterDelay(context, delayMs)
    }

    suspend fun syncFromPreferences(context: Context) {
        val appContext = context.applicationContext
        val config = ApiConfigStore(appContext).configFlow.first()
        syncReminder(
            context = appContext,
            enabled = config.chatReminderEnabled,
            intervalHours = config.chatReminderIntervalHours,
            lastUserActivityAt = config.lastUserActivityAt
        )
    }

    /**
     * Posts a friendly reminder notification inviting the user back to chat with their AI.
     * IMPORTANT: Does NOT insert any message into Room or alter chat previews/stats.
     */
    suspend fun showReminderNotification(
        context: Context,
        isTest: Boolean = false
    ): Boolean {
        val appContext = context.applicationContext
        val localized = LocalePreferenceHelper.wrapContext(appContext)
        if (!MacroPermissionHelper.hasNotificationPermission(appContext)) {
            return false
        }
        ensureChannel(appContext)

        val config = runCatching {
            ApiConfigStore(appContext).configFlow.first()
        }.getOrDefault(ApiConfig())

        val targetProfile = resolveTargetProfile(appContext)
        val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
            profile = targetProfile,
            justCharacterEventEnabled = config.justCharacterEventEnabled
        )
        val userName = config.userName.trim()
        val greetingTarget = if (userName.isNotBlank()) "$userName, " else ""
        val displayName = targetProfile.displayName()
        val bodyText = buildReminderCopy(
            context = localized,
            aiName = displayName,
            greetingPrefix = greetingTarget,
            rawUserName = userName,
            isTest = isTest,
            isObsessive = isObsessive
        )

        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val tapPendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = loadCircularAvatarBitmap(targetProfile.avatarPath)
        val builder = NotificationCompat.Builder(appContext, CHANNEL_CHAT_REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (isObsessive) "$displayName ♥" else displayName)
            .setContentText(bodyText)
            .setSubText(
                if (isObsessive) {
                    localized.getString(R.string.macro_obsessive_subtext, localized.getString(R.string.app_name))
                } else {
                    localized.getString(R.string.app_name)
                }
            )
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(tapPendingIntent)

        if (isObsessive) {
            builder.setColor(0xFFBE123C.toInt())
        }

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        return try {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private suspend fun resolveTargetProfile(context: Context): AiProfileEntity {
        return runCatching {
            val dao = NexoDatabase.getInstance(context).chatDao()
            val latestSingleConv = dao.getSingleConversationsOnce().firstOrNull()
            if (latestSingleConv != null) {
                dao.getAiProfile(latestSingleConv.personaId)
                    ?: DefaultAiProfiles.defaults.firstOrNull { it.id == latestSingleConv.personaId }
                    ?: DefaultAiProfiles.defaults.first()
            } else {
                dao.getAiProfile(DefaultAiProfiles.defaults.first().id)
                    ?: DefaultAiProfiles.defaults.first()
            }
        }.getOrDefault(DefaultAiProfiles.defaults.first())
    }

    private fun buildReminderCopy(
        context: Context,
        aiName: String,
        greetingPrefix: String,
        rawUserName: String,
        isTest: Boolean,
        isObsessive: Boolean
    ): String {
        if (isObsessive) {
            val addressed = rawUserName.ifBlank { "mi amor" }
            if (isTest) {
                return context.getString(R.string.reminder_obsessive_test, greetingPrefix, aiName)
                    .replace("¡ , ", "")
            }
            val obsessiveTemplates = listOf(
                context.getString(R.string.reminder_obsessive_1, greetingPrefix, aiName),
                context.getString(R.string.reminder_obsessive_2, aiName),
                context.getString(R.string.reminder_obsessive_3, addressed, aiName)
            )
            val index = ((System.currentTimeMillis() / 1_000L) % obsessiveTemplates.size).toInt()
            return obsessiveTemplates[index].trim()
        }
        if (isTest) {
            return context.getString(R.string.reminder_copy_test, greetingPrefix, aiName)
                .replace("¡Hola , ", "¡Hola! ")
        }
        val templates = listOf(
            context.getString(R.string.reminder_copy_1, greetingPrefix, aiName),
            context.getString(R.string.reminder_copy_2, aiName),
            context.getString(R.string.reminder_copy_3, aiName),
            context.getString(R.string.reminder_copy_4, greetingPrefix.replaceFirstChar { it.uppercase() }, aiName)
        )
        val index = ((System.currentTimeMillis() / 1_000L) % templates.size).toInt()
        return templates[index].replace("¡ , ", "¡")
    }

    private fun buildAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ChatReminderReceiver::class.java).apply {
            action = ACTION_FIRE_CHAT_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun loadCircularAvatarBitmap(avatarPath: String?): Bitmap? {
        if (avatarPath.isNullOrBlank()) return null
        val file = File(avatarPath)
        if (!file.exists()) return null
        return runCatching {
            val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            Bitmap.createScaledBitmap(raw, 128, 128, true)
        }.getOrNull()
    }
}

class ChatReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ChatReminderManager.ACTION_FIRE_CHAT_REMINDER) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val config = ApiConfigStore(appContext).configFlow.first()
                if (config.chatReminderEnabled &&
                    MacroPermissionHelper.hasNotificationPermission(appContext)
                ) {
                    ChatReminderManager.showReminderNotification(appContext, isTest = false)
                    ChatReminderManager.scheduleReminderInHours(
                        context = appContext,
                        intervalHours = config.chatReminderIntervalHours
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
