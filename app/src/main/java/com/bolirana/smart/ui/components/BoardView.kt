package com.bolirana.smart.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.bolirana.smart.HoleLit
import com.bolirana.smart.data.AdminSettings
import com.bolirana.smart.domain.GameEngine

// Posición normalizada (x, y) de cada uno de los 14 huecos; y=0 es el fondo (lejos del jugador).
private val HOLE_POS: Map<Char, Pair<Float, Float>> = mapOf(
    'B' to (0.22f to 0.10f), 'R' to (0.50f to 0.10f), 'U' to (0.78f to 0.10f),
    'r' to (0.50f to 0.28f), 'A' to (0.14f to 0.28f), 'C' to (0.86f to 0.28f),
    'D' to (0.28f to 0.46f), 'F' to (0.72f to 0.46f),
    'G' to (0.12f to 0.64f), 'H' to (0.37f to 0.64f), 'I' to (0.63f to 0.64f), 'J' to (0.88f to 0.64f),
    'K' to (0.26f to 0.84f), 'L' to (0.74f to 0.84f)
)

/** Tablero de 14 huecos en perspectiva; el hueco donde cae la bola se ilumina. */
@Composable
fun BoardView(admin: AdminSettings, lit: HoleLit?, modifier: Modifier = Modifier, target: Char? = null) {
    val ringAlpha by rememberInfiniteTransition(label = "tgt").animateFloat(0.25f, 1f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "a")
    val glow = remember { Animatable(0f) }
    LaunchedEffect(lit?.key) {
        if (lit != null) {
            glow.snapTo(1f)
            glow.animateTo(0f, tween(1000))
        }
    }
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        val w = size.width; val h = size.height
        fun px(x: Float, y: Float) = Offset((0.5f + (x - 0.5f) * (0.55f + 0.45f * y)) * w, (0.03f + y * 0.94f) * h)

        val board = Path().apply {
            val a = px(0f, 0f); val b = px(1f, 0f); val c = px(1f, 1f); val d = px(0f, 1f)
            moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
        }
        drawPath(board, Brush.verticalGradient(listOf(Color(0xFF29B6F6), Color(0xFF0D47A1))))
        drawPath(board, Color(0xCCFFFFFF), style = Stroke(3.dp.toPx()))

        HOLE_POS.forEach { (code, pos) ->
            val c = px(pos.first, pos.second)
            val r = w * (0.036f + 0.032f * pos.second)
            drawOval(Color(0xFF021027), Offset(c.x - r, c.y - r * 0.55f), Size(2 * r, 1.1f * r))
            drawOval(Color(0xFF64B5F6), Offset(c.x - r, c.y - r * 0.55f), Size(2 * r, 1.1f * r), style = Stroke(2.dp.toPx()))
            if (target == code) {
                drawOval(Color(0xFF00E676).copy(alpha = ringAlpha), Offset(c.x - r * 1.5f, c.y - r * 0.9f),
                    Size(3f * r, 1.8f * r), style = Stroke(4.dp.toPx()))
            }
            if (lit?.code == code && glow.value > 0f) {
                drawOval(Color(0xFFFFEB3B).copy(alpha = glow.value * 0.9f),
                    Offset(c.x - r * 1.6f, c.y - r * 0.95f), Size(3.2f * r, 1.9f * r))
            }
            val label = when (code) {
                'R' -> "RANA"; 'r' -> "ranas"; 'B' -> "BOT"; 'U' -> "RUL"
                else -> GameEngine.pointsFor(code, admin).toString()
            }
            val special = code in "RrBU"
            val layout = measurer.measure(
                label,
                TextStyle(fontSize = (r * 0.8f).toSp(), fontWeight = FontWeight.Black,
                    color = if (special) Color(0xFFFFD54F) else Color.White)
            )
            drawText(layout, topLeft = Offset(c.x - layout.size.width / 2f, c.y - layout.size.height / 2f))
        }
    }
}
