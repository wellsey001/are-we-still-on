package com.wellsey.stillon

import android.content.Context
import android.content.Intent
import com.wellsey.stillon.data.PlanStore
import com.wellsey.stillon.ui.theme.ThemeChoice
import com.wellsey.stillon.ui.theme.ThemeStore
import java.time.ZoneId

/** What this app adds to its link with Knock-Off. Suite.java checks who's asking. */
object SuiteHooks : SuiteBase() {
    override fun searches() = true

    override fun search(ctx: Context, text: String): List<Suite.Hit> =
        PlanStore.plans.value.filter { p -> listOf(p.title, p.chat, p.place.orEmpty()).any { it.contains(text, ignoreCase = true) } }
            .sortedByDescending { it.updated }.take(20).map { p ->
                val at = p.date?.atTime(p.time ?: java.time.LocalTime.NOON)?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: 0L
                Suite.Hit(p.title, listOfNotNull(p.chat, p.place).filter { it.isNotBlank() }.joinToString(" · "), at, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_PLAN, p.id))
            }

    override fun look(ctx: Context, mode: Int, accent: Int) {
        // Android switches this app to light or dark, so its own theme needs to follow the system
        if (mode != 0) ThemeStore.set(ThemeChoice.System)
    }
}
