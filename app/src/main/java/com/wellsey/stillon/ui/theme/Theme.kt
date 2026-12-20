package com.wellsey.stillon.ui.theme

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeChoice(val label: String) { System("Match system"), Night("Night out"), Day("Daytime") }

/** Every colour the screens use. */
@Immutable
data class StillOnColors(
    val isLight: Boolean,
    val bg: Color,
    val glows: List<Color>,
    val text: Color,
    val dim: Color,
    val faint: Color,
    val accent: Color,
    val onAccent: Color,
    val card: Color,
    val edgeTop: Color,
    val edgeBottom: Color,
    val popup: Color,
    val good: Color,
    val warn: Color,
    val bad: Color,
    val wordmark: List<Color>,
)

val NightColors = StillOnColors(
    isLight = false,
    bg = Color(0xFF0C0E1A),
    glows = listOf(Color(0x55FF7A59), Color(0x45A78BFA), Color(0x40FFC857)),
    text = Color.White,
    dim = Color(0xB3FFFFFF),
    faint = Color(0x73FFFFFF),
    accent = Color(0xFFFF7A59),
    onAccent = Color(0xFF1A0E0A),
    card = Color(0x14FFFFFF),
    edgeTop = Color(0x38FFFFFF),
    edgeBottom = Color(0x0AFFFFFF),
    popup = Color(0xFF1C2033),
    good = Color(0xFF34D399),
    warn = Color(0xFFFFC857),
    bad = Color(0xFFFF5A6E),
    wordmark = listOf(Color(0xFFFF7A59), Color(0xFFFFC857), Color(0xFFA78BFA)),
)

val DayColors = StillOnColors(
    isLight = true,
    bg = Color(0xFFFFF6EF),
    glows = listOf(Color(0x66FF9A7A), Color(0x40A78BFA), Color(0x55FFD27A)),
    text = Color(0xFF2A1A14),
    dim = Color(0xB32A1A14),
    faint = Color(0x802A1A14),
    accent = Color(0xFFE5532F),
    onAccent = Color.White,
    card = Color(0xB3FFFFFF),
    edgeTop = Color.White,
    edgeBottom = Color(0x1A2A1A14),
    popup = Color.White,
    good = Color(0xFF0F9B6C),
    warn = Color(0xFFB45309),
    bad = Color(0xFFD12E45),
    wordmark = listOf(Color(0xFFE5532F), Color(0xFFD97706), Color(0xFF7C3AED)),
)

val LocalColors = staticCompositionLocalOf { NightColors }

object ThemeStore {
    private var prefs: SharedPreferences? = null
    private val _choice = MutableStateFlow(ThemeChoice.System)
    val choice: StateFlow<ThemeChoice> = _choice

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("theme", Context.MODE_PRIVATE)
        prefs = p
        _choice.value = p.getString("theme", null)
            ?.let { n -> ThemeChoice.entries.firstOrNull { it.name == n } } ?: ThemeChoice.System
    }

    fun set(c: ThemeChoice) {
        _choice.value = c
        prefs?.edit()?.putString("theme", c.name)?.apply()
    }
}

@Composable
fun StillOnTheme(content: @Composable () -> Unit) {
    val choice by ThemeStore.choice.collectAsState()
    val dark = isSystemInDarkTheme()
    val colors = when (choice) {
        ThemeChoice.System -> if (dark) NightColors else DayColors
        ThemeChoice.Night -> NightColors
        ThemeChoice.Day -> DayColors
    }.let { c ->
        // The accent picked for every app in Knock-Off, if there is one
        val picked = com.wellsey.stillon.Suite.accent(androidx.compose.ui.platform.LocalContext.current)
        if (picked == 0) c else c.copy(accent = Color(com.wellsey.stillon.Suite.tuned(picked, !c.isLight)))
    }
    val base = if (colors.isLight) lightColorScheme() else darkColorScheme()
    val scheme = base.copy(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        background = colors.bg,
        onBackground = colors.text,
        surface = colors.popup,
        onSurface = colors.text,
        onSurfaceVariant = colors.dim,
        surfaceContainerLow = colors.popup,
        surfaceContainer = colors.popup,
        surfaceContainerHigh = colors.popup,
        surfaceContainerHighest = colors.popup,
        outline = colors.faint,
    )
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            (view.context as? Activity)?.window?.let { w ->
                val c = WindowCompat.getInsetsController(w, view)
                c.isAppearanceLightStatusBars = colors.isLight
                c.isAppearanceLightNavigationBars = colors.isLight
            }
        }
    }
    CompositionLocalProvider(LocalColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
