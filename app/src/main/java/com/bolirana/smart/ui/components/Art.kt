package com.bolirana.smart.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

/** Ilustraciones de respaldo dibujadas por código (la Fase 2 las reemplaza por archivos del usuario). */

@Composable
fun FrogArt(modifier: Modifier = Modifier, body: Color = Color(0xFF4CAF50)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawOval(body, Offset(w * 0.1f, h * 0.3f), Size(w * 0.8f, h * 0.65f))
        drawOval(Color(0xFFC5E1A5), Offset(w * 0.25f, h * 0.5f), Size(w * 0.5f, h * 0.4f))
        for (sx in listOf(0.28f, 0.72f)) {
            drawCircle(body, w * 0.16f, Offset(w * sx, h * 0.3f))
            drawCircle(Color.White, w * 0.11f, Offset(w * sx, h * 0.3f))
            drawCircle(Color.Black, w * 0.05f, Offset(w * sx, h * 0.31f))
        }
        drawArc(
            Color(0xFF1B5E20), 20f, 140f, false, Offset(w * 0.3f, h * 0.52f), Size(w * 0.4f, h * 0.22f),
            style = Stroke(w * 0.025f, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun BottleArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val glass = Color(0xFFFFB300)
        drawRoundRect(glass, Offset(w * 0.32f, h * 0.38f), Size(w * 0.36f, h * 0.58f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f))
        drawRect(glass, Offset(w * 0.42f, h * 0.1f), Size(w * 0.16f, h * 0.32f))
        drawRect(Color(0xFFB0BEC5), Offset(w * 0.4f, h * 0.05f), Size(w * 0.2f, h * 0.06f))
        drawRect(Color(0xFFFFF8E1), Offset(w * 0.32f, h * 0.55f), Size(w * 0.36f, h * 0.2f))
        drawRect(Color(0x55FFFFFF), Offset(w * 0.36f, h * 0.42f), Size(w * 0.05f, h * 0.5f))
    }
}

@Composable
fun RouletteArt(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "rul")
    val rot by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "r")
    Canvas(modifier) {
        val colors = listOf(Color(0xFFE53935), Color(0xFFFFC107), Color(0xFF43A047), Color(0xFF1E88E5))
        rotate(rot) {
            for (i in 0 until 8) {
                drawArc(colors[i % 4], i * 45f, 45f, true, Offset.Zero, size)
            }
        }
        drawCircle(Color(0xFF212121), size.minDimension * 0.12f)
        val pw = size.width
        val p = Path().apply { moveTo(pw * 0.5f, 0f); lineTo(pw * 0.44f, -pw * 0.08f); lineTo(pw * 0.56f, -pw * 0.08f); close() }
        drawPath(p, Color.White)
    }
}

@Composable
fun CrownArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val gold = Color(0xFFFFC107)
        val p = Path().apply {
            moveTo(w * 0.1f, h * 0.8f); lineTo(w * 0.1f, h * 0.35f); lineTo(w * 0.3f, h * 0.55f)
            lineTo(w * 0.5f, h * 0.2f); lineTo(w * 0.7f, h * 0.55f); lineTo(w * 0.9f, h * 0.35f)
            lineTo(w * 0.9f, h * 0.8f); close()
        }
        drawPath(p, gold)
        drawRect(Color(0xFFFFA000), Offset(w * 0.1f, h * 0.72f), Size(w * 0.8f, h * 0.12f))
        for ((cx, cy) in listOf(0.1f to 0.35f, 0.5f to 0.2f, 0.9f to 0.35f)) {
            drawCircle(Color(0xFFFF5252), w * 0.05f, Offset(w * cx, h * cy))
        }
        for (cx in listOf(0.3f, 0.5f, 0.7f)) drawCircle(Color(0xFF29B6F6), w * 0.035f, Offset(w * cx, h * 0.78f))
    }
}

private data class Piece(val x: Float, val y: Float, val speed: Float, val hue: Float)

@Composable
fun Confetti(modifier: Modifier = Modifier) {
    val pieces = remember {
        List(90) { Piece(Random.nextFloat(), Random.nextFloat(), 0.5f + Random.nextFloat(), Random.nextFloat() * 360f) }
    }
    val inf = rememberInfiniteTransition(label = "conf")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(5000, easing = LinearEasing)), label = "t")
    Canvas(modifier) {
        pieces.forEach { p ->
            val y = ((p.y + t * p.speed) % 1f) * size.height
            val x = p.x * size.width + sin(t * 12.56f + p.y * 10f) * 20f
            drawCircle(Color.hsv(p.hue, 0.9f, 1f), 6.dp.toPx(), Offset(x, y))
        }
    }
}
