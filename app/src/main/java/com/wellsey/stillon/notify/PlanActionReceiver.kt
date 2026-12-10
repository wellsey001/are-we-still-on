package com.wellsey.stillon.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.wellsey.stillon.MainActivity
import com.wellsey.stillon.data.PlanActions
import com.wellsey.stillon.data.PlanStore
import com.wellsey.stillon.data.Status

/** The buttons on plan notifications. */
class PlanActionReceiver : BroadcastReceiver() {
    companion object {
        const val ADD = "com.wellsey.stillon.ADD"
        const val DISMISS = "com.wellsey.stillon.DISMISS"
        const val UNCALENDAR = "com.wellsey.stillon.UNCALENDAR"
        const val STILL_ON = "com.wellsey.stillon.STILL_ON"
        const val CALL_OFF = "com.wellsey.stillon.CALL_OFF"
        val ALL = listOf(ADD, DISMISS, UNCALENDAR, STILL_ON, CALL_OFF)
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        PlanStore.init(ctx)
        val id = intent.getLongExtra(MainActivity.EXTRA_PLAN, -1)
        val plan = PlanStore.get(id) ?: return
        Notifier.cancel(ctx, plan)
        when (intent.action) {
            ADD -> {
                val ok = PlanActions.addToCalendar(ctx, plan)
                Toast.makeText(
                    ctx,
                    if (ok) "Added to your calendar" else "Couldn't add it: open the app to check calendar access",
                    Toast.LENGTH_SHORT,
                ).show()
            }
            DISMISS -> PlanActions.dismiss(ctx, plan)
            UNCALENDAR -> PlanActions.removeFromCalendar(ctx, plan)
            STILL_ON -> PlanActions.setStatus(plan, Status.On)
            CALL_OFF -> PlanActions.setStatus(plan, Status.Off)
        }
    }
}
