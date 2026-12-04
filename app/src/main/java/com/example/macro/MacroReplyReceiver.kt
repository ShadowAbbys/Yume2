package com.example.macro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.RemoteInput
import com.example.data.local.NexoDatabase
import com.example.data.preferences.ApiConfigStore
import com.example.data.remote.AiChatService
import com.example.data.repository.ChatRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MacroReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_REPLY_MACRO) return
        val remoteInput = RemoteInput.getResultsFromIntent(intent)
        val replyText = remoteInput?.getCharSequence(EXTRA_REPLY_TEXT)?.toString()?.trim() ?: return
        if (replyText.isBlank()) return

        val macroId = intent.getLongExtra(EXTRA_MACRO_ID, -1L)
        val personaId = intent.getStringExtra(EXTRA_PERSONA_ID) ?: return
        val replyTurn = intent.getIntExtra(EXTRA_REPLY_TURN, 0)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (macroId <= 0L) return

        val appContext = context.applicationContext
        if (notificationId > 0) {
            androidx.core.app.NotificationManagerCompat.from(appContext).cancel(notificationId)
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val database = NexoDatabase.getInstance(appContext)
                val configStore = ApiConfigStore(appContext)
                val aiChatService = AiChatService()
                val repository = ChatRepository(database.chatDao(), configStore, aiChatService)

                repository.handleMacroUserReply(appContext, macroId, personaId, replyTurn, replyText)
            } catch (e: Exception) {
                Log.e(TAG, "Error handling macro notification reply", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val TAG = "MacroReplyReceiver"
        const val ACTION_REPLY_MACRO = "com.example.action.REPLY_MACRO"
        const val EXTRA_REPLY_TEXT = "extra_reply_text"
        const val EXTRA_MACRO_ID = "extra_macro_id"
        const val EXTRA_PERSONA_ID = "extra_persona_id"
        const val EXTRA_REPLY_TURN = "extra_reply_turn"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
