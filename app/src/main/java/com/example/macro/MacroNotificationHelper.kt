package com.example.macro

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AiMacroEntity
import com.example.data.local.AiProfileEntity
import java.io.File

object MacroNotificationHelper {

    const val CHANNEL_AI_MACROS = "yumechat_ai_macros"
    const val CHANNEL_MONITOR = "yumechat_macro_monitor"
    const val EXTRA_OPEN_CONVERSATION_ID = "extra_open_conversation_id"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val alertsChannel = NotificationChannel(
            CHANNEL_AI_MACROS,
            context.getString(R.string.macro_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.macro_channel_desc)
            enableVibration(true)
        }

        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR,
            context.getString(R.string.macro_monitor_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.macro_monitor_channel_desc)
            setShowBadge(false)
        }

        manager.createNotificationChannel(alertsChannel)
        manager.createNotificationChannel(monitorChannel)
    }

    fun buildMonitorNotification(context: Context, activeCount: Int): android.app.Notification {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_MONITOR)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(
                context.getString(R.string.macro_monitor_notification_body, activeCount)
            )
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun postAiMacroNotification(
        context: Context,
        macro: AiMacroEntity,
        profile: AiProfileEntity,
        messageText: String,
        conversationId: Long?
    ): Boolean {
        if (!MacroPermissionHelper.hasNotificationPermission(context)) {
            return false
        }
        ensureChannels(context)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (conversationId != null && conversationId > 0L) {
                putExtra(EXTRA_OPEN_CONVERSATION_ID, conversationId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            (macro.id.toInt() and 0x7FFF) + 1000,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIconBitmap = loadCircularAvatarBitmap(profile.avatarPath)

        val builder = NotificationCompat.Builder(context, CHANNEL_AI_MACROS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(profile.name)
            .setContentText(messageText)
            .setSubText(macro.targetAppName)
            .setStyle(NotificationCompat.BigTextStyle().bigText(messageText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (largeIconBitmap != null) {
            builder.setLargeIcon(largeIconBitmap)
        }

        val notifId = ((macro.id * 31L + System.currentTimeMillis() % 10000L).toInt())
            .coerceAtLeast(100)

        return try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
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
