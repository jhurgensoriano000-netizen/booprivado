package com.bolirana.smart.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.bolirana.smart.serial.LedMode
import kotlin.math.sin

private val TAU = (2.0 * Math.PI).toFloat()

/** Marco neón perimetral; sincronizado con el modo de la cinta LED del mueble. */
@Composable
fun NeonFrame(mode: LedMode, modifier: Modifier = Modifier) {
    var phase by remember { mutableFloatStateOf(0f) }
    val speed = when (mode) {
        LedMode.NORMAL -> 0.25f
        LedMode.ACIERTO -> 1.2f
        LedMode.MONONA -> 1.0f
        LedMode.BLANQUEADA -> 1.0f
        else -> 0.15f
    }
    val currentSpeed by rememberUpdatedState(speed)
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            val n = withFrameNanos { it }
            phase = (phase + (n - last) / 1e9f * currentSpeed) % 1f
            last = n
        }
    }
    Canvas(modifier) {
        val inset = 8.dp.toPx()
        val w = size.width - 2 * inset
        val h = size.height - 2 * inset
        val per = 2 * (w + h)
        val count = 180
        val r = 3.2.dp.toPx()
        for (i in 0 until count) {
            val d = i.toFloat() / count
            val p = pointOnRect(d * per, w, h)
            val c = Offset(p.x + inset, p.y + inset)
            val col = ledColor(mode, d, phase)
            drawCircle(col.copy(alpha = 0.22f), r * 2.4f, c)
            drawCircle(col, r, c)
        }
    }
}

private fun pointOnRect(pos: Float, w: Float, h: Float): Offset = when {
    pos < w -> Offset(pos, 0f)
    pos < w + h -> Offset(w, pos - w)
    pos < 2 * w + h -> Offset(w - (pos - w - h), h)
    else -> Offset(0f, h - (pos - 2 * w - h))
}

private fun ledColor(mode: LedMode, d: Float, phase: Float): Color = when (mode) {
    LedMode.NORMAL -> Color.hsv(240f + 70f * sin(TAU * (d * 2f + phase)), 0.85f, 1f)
    LedMode.ACIERTO ->
        if (((d * 24f + phase * 24f).toInt()) % 2 == 0) Color(0xFF00FF66) else Color(0xFFFFD700)
    LedMode.MONONA -> Color.hsv(((d + phase) * 360f) % 360f, 1f, 1f)
    LedMode.BLANQUEADA ->
        if ((phase * 8f).toInt() % 2 == 0) Color(0xFFFF1111) else Color(0xFF330000)
    LedMode.COLOR_AZUL -> Color(0xFF2979FF)
    LedMode.COLOR_VERDE -> Color(0xFF00E676)
    LedMode.COLOR_ROJO -> Color(0xFFFF1744)
    LedMode.COLOR_MORADO -> Color(0xFFD500F9)
    LedMode.APAGADO -> Color(0x11FFFFFF)
}
