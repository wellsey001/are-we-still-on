package com.wellsey.stillon.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.wellsey.stillon.MainActivity
import com.wellsey.stillon.R
import com.wellsey.stillon.data.Format
import com.wellsey.stillon.data.Plan
import com.wellsey.stillon.data.PlanStore
import com.wellsey.stillon.data.PlanTiming
import com.wellsey.stillon.data.Review
import com.wellsey.stillon.data.Rsvp
import com.wellsey.stillon.data.Status
import java.time.LocalDate

/** The "Coming up" home-screen widget: your next three plans. */
class PlanWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
        PlanStore.init(ctx)
        update(ctx)
    }

    companion object {
        private val rows = listOf(
            Triple(R.id.row1, R.id.title1, R.id.when1),
            Triple(R.id.row2, R.id.title2, R.id.when2),
            Triple(R.id.row3, R.id.title3, R.id.when3),
        )

        /** Plans that haven't happened yet and aren't binned, soonest first. */
        fun upcoming(plans: List<Plan>, today: LocalDate = LocalDate.now()): List<Plan> =
            plans.filter { it.review != Review.Dismissed && it.date != null && !PlanTiming.isOver(it) }
                .sortedWith(compareBy<Plan>({ it.date }, { it.time ?: java.time.LocalTime.MIN }))

        fun update(ctx: Context) {
            val manager = AppWidgetManager.getInstance(ctx) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(ctx, PlanWidget::class.java))
            if (ids.isEmpty()) return
            val list = upcoming(PlanStore.plans.value)
            val views = RemoteViews(ctx.packageName, R.layout.widget_plans)

            views.setOnClickPendingIntent(R.id.widget_root, open(ctx, null))
            views.setTextViewText(R.id.count, if (list.size > 3) "+${list.size - 3} more" else "")
            views.setViewVisibility(R.id.empty, if (list.isEmpty()) View.VISIBLE else View.GONE)

            rows.forEachIndexed { i, (row, title, whenView) ->
                val plan = list.getOrNull(i)
                if (plan == null) {
                    views.setViewVisibility(row, View.GONE)
                } else {
                    views.setViewVisibility(row, View.VISIBLE)
                    val prefix = if (plan.review == Review.New) "New: " else ""
                    views.setTextViewText(title, prefix + plan.title)
                    views.setTextViewText(whenView, details(plan))
                    views.setTextColor(whenView, if (plan.status == Status.Off) 0xFFFF5A6E.toInt() else 0xFFFF9A7F.toInt())
                    views.setOnClickPendingIntent(row, open(ctx, plan))
                }
            }
            manager.updateAppWidget(ids, views)
        }

        private fun details(plan: Plan): String {
            if (plan.status == Status.Off) return "Might be off · ${Format.whenOf(plan)}"
            val coming = plan.people.count { it.value == Rsvp.In }
            return listOfNotNull(
                Format.whenOf(plan),
                plan.place,
                if (plan.group && coming > 0) "$coming in" else null,
            ).joinToString(" · ")
        }

        private fun open(ctx: Context, plan: Plan?): PendingIntent {
            val i = Intent(ctx, MainActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (plan != null) i.putExtra(MainActivity.EXTRA_PLAN, plan.id)
            val code = 900_000 + (plan?.let { (it.id % 90_000).toInt() } ?: 0)
            return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}
