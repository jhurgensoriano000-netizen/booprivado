package com.bolirana.smart.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.sin
import kotlin.random.Random

private data class Star(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float)

/** Fondo de respaldo (Fase 2 agrega video/GIF/Ken Burns): estrellas y estelas neón a 60 FPS. */
@Composable
fun SpaceBackground(modifier: Modifier = Modifier) {
    val stars = remember {
        List(150) {
            Star(Random.nextFloat(), Random.nextFloat(), 0.01f + Random.nextFloat() * 0.05f,
                0.6f + Random.nextFloat() * 2.2f, Random.nextFloat() * 6.28f)
        }
    }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            val n = withFrameNanos { it }
            time += (n - last) / 1e9f
            last = n
        }
    }
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF050818), Color(0xFF0B1240), Color(0xFF1A0B3B))))
        for (k in 0 until 5) {
            val y = size.height * (0.15f + 0.17f * k)
            val x = ((time * (0.08f + 0.03f * k) + k * 0.23f) % 1.4f - 0.2f) * size.width
            val col = if (k % 2 == 0) Color(0xFF00E5FF) else Color(0xFFD500F9)
            drawRect(
                Brush.horizontalGradient(listOf(Color.Transparent, col.copy(alpha = 0.35f), Color.Transparent),
                    startX = x, endX = x + size.width * 0.35f),
                topLeft = Offset(x, y), size = Size(size.width * 0.35f, 3.dp.toPx())
            )
        }
        stars.forEach { s ->
            val x = ((s.x + time * s.speed) % 1f) * size.width
            val a = 0.5f + 0.5f * sin(time * 2f + s.phase)
            drawCircle(Color.White.copy(alpha = 0.25f + 0.6f * a), s.size.dp.toPx() * 0.6f, Offset(x, s.y * size.height))
        }
        drawRect(Color(0x55000000)) // capa oscura para legibilidad
    }
}
