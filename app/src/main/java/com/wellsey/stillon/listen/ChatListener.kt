package com.wellsey.stillon.listen

import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationManagerCompat

/**
 * Android hands this every notification once you allow notification access. It only looks at
 * the chat apps listed in [com.wellsey.stillon.data.Source], and only reads them: it never
 * dismisses, replies to or changes them, and nothing is sent anywhere.
 */
class ChatListener : NotificationListenerService() {

    override fun onListenerConnected() {
        connected = true
        // Catch up on chats that were already sitting in the notification shade
        try {
            activeNotifications?.forEach { handle(it) }
        } catch (_: Exception) {
        }
    }

    override fun onListenerDisconnected() {
        connected = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn)

    private fun handle(sbn: StatusBarNotification) {
        try {
            PlanEngine.onNotification(applicationContext, MessageReader.read(applicationContext, sbn))
        } catch (e: Exception) {
            Log.w("StillOn", "Couldn't read a notification from ${sbn.packageName}", e)
        }
    }

    companion object {
        @Volatile
        private var connected = false

        fun isAllowed(ctx: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

        /** Asks Android to reconnect the listener if it has dropped, e.g. after the app was updated. */
        fun rebind(ctx: Context) {
            if (connected || !isAllowed(ctx)) return
            try {
                requestRebind(ComponentName(ctx, ChatListener::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
