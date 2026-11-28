package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.os.Build
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.SocialNotification
import com.example.data.local.SocialNotificationType
import com.example.macro.MacroPermissionHelper
import kotlin.math.min

object SocialNotificationHelper {

    const val CHANNEL_SOCIAL = "yumechat_social_interactions"
    const val EXTRA_OPEN_FORUM_NOTIFICATIONS = "extra_open_forum_notifications"
    const val EXTRA_SOCIAL_NOTIFICATION_ID = "extra_social_notification_id"
    const val EXTRA_SOCIAL_TYPE = "extra_social_type"
    const val EXTRA_SOCIAL_POST_ID = "extra_social_post_id"
    const val EXTRA_SOCIAL_ACTOR_UID = "extra_social_actor_uid"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            CHANNEL_SOCIAL,
            context.getString(R.string.social_notif_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.social_notif_channel_desc)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun notifySocialEvent(context: Context, notification: SocialNotification) {
        if (!MacroPermissionHelper.hasNotificationPermission(context)) return
        ensureChannel(context)

        val title = when (notification.type) {
            SocialNotificationType.FOLLOW -> "${notification.actorName} comenzó a seguirte"
            SocialNotificationType.COMMENT -> "${notification.actorName} comentó en tu publicación"
            else -> "A ${notification.actorName} le gustó tu publicación"
        }
        val body = when (notification.type) {
            SocialNotificationType.FOLLOW -> if (notification.actorUsername.isNotBlank()) {
                "@${notification.actorUsername} ahora te sigue en YumeFeed"
            } else {
                "Toca para ver su perfil"
            }
            SocialNotificationType.COMMENT -> notification.commentPreview.ifBlank {
                notification.postPreview.ifBlank { "Toca para leer el comentario" }
            }
            else -> notification.postPreview.ifBlank { "Toca para ver tu publicación" }
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_FORUM_NOTIFICATIONS, true)
            putExtra(EXTRA_SOCIAL_NOTIFICATION_ID, notification.id)
            putExtra(EXTRA_SOCIAL_TYPE, notification.type)
            putExtra(EXTRA_SOCIAL_POST_ID, notification.postId)
            putExtra(EXTRA_SOCIAL_ACTOR_UID, notification.actorUid)
        }
        val requestCode = (notification.id.hashCode() and 0x7FFF) + 9000
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_SOCIAL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        decodeCircularAvatarBitmap(notification.actorAvatarUrl)?.let { bmp ->
            builder.setLargeIcon(bmp)
        }

        val notifId = (notification.id.hashCode() and 0x7FFFFFFF).coerceAtLeast(10_000)
        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        }
    }

    private fun decodeCircularAvatarBitmap(source: String): Bitmap? {
        if (!source.startsWith("data:image", ignoreCase = true)) return null
        return runCatching {
            val base64 = source.substringAfter("base64,", "")
            if (base64.isBlank()) return null
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val size = min(raw.width, raw.height).coerceAtLeast(1)
            val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = Rect(0, 0, size, size)
            canvas.drawARGB(0, 0, 0, 0)
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            val left = (raw.width - size) / 2
            val top = (raw.height - size) / 2
            canvas.drawBitmap(raw, Rect(left, top, left + size, top + size), rect, paint)
            output
        }.getOrNull()
    }
}
