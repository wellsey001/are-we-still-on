package com.wellsey.stillon.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wellsey.stillon.ui.theme.LocalColors
import kotlin.math.cos
import kotlin.math.sin

/** A frosted-glass panel: a see-through fill with a soft lit edge along the top. */
@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp), fill: Color = LocalColors.current.card): Modifier {
    val t = LocalColors.current
    return this
        .clip(shape)
        .background(fill)
        .border(1.dp, Brush.verticalGradient(listOf(t.edgeTop, t.edgeBottom)), shape)
}

/** The background: three slow-drifting glows of colour behind the glass. */
@Composable
fun GlowBackground(content: @Composable BoxScope.() -> Unit) {
    val t = LocalColors.current
    val anim = rememberInfiniteTransition(label = "glow")
    val p by anim.animateFloat(
        initialValue = 0f, targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(40_000, easing = LinearEasing), RepeatMode.Restart),
        label = "drift",
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(t.bg)
            .drawBehind {
                val w = size.width
                val h = size.height
                val spots = listOf(
                    Offset(w * (0.15f + 0.1f * cos(p)), h * (0.12f + 0.05f * sin(p))),
                    Offset(w * (0.9f + 0.08f * sin(p)), h * (0.4f + 0.06f * cos(p))),
                    Offset(w * (0.3f + 0.1f * sin(p + 1f)), h * (0.85f + 0.05f * cos(p + 2f))),
                )
                spots.forEachIndexed { i, c ->
                    val r = w * 0.75f
                    drawCircle(Brush.radialGradient(listOf(t.glows[i], Color.Transparent), center = c, radius = r), r, c)
                }
            },
        content = content,
    )
}

/** A small rounded button for actions on a card. */
@Composable
fun Pill(
    text: String,
    icon: ImageVector? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val t = LocalColors.current
    val fg = when {
        !enabled -> t.faint
        primary -> t.onAccent
        else -> t.text
    }
    val mod = if (primary && enabled) Modifier.clip(CircleShape).background(t.accent)
    else Modifier.glass(CircleShape)
    Row(
        mod
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        Text(text, color = fg, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
    }
}

/** A coloured tag, like "WhatsApp" or "Might be off". */
@Composable
fun Tag(text: String, color: Color) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(text, color = color, style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold))
    }
}

/** "Are We Still On?" in a warm gradient. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun Wordmark(size: Int = 30) {
    val t = LocalColors.current
    Text(
        "Are We Still On?",
        style = TextStyle(
            brush = Brush.linearGradient(t.wordmark),
            fontSize = size.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.5).sp,
        ),
    )
}
