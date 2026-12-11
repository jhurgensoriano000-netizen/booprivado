package com.bolirana.smart.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope

private val SEGS = mapOf(
    '0' to "abcdef", '1' to "bc", '2' to "abdeg", '3' to "abcdg", '4' to "bcfg",
    '5' to "acdfg", '6' to "acdefg", '7' to "abc", '8' to "abcdefg", '9' to "abcdfg", '-' to "g"
)

/** Dígitos de 7 segmentos dibujados por código (sin fuentes externas). */
@Composable
fun LedDigits(text: String, modifier: Modifier = Modifier, color: Color = Color(0xFFFFC107)) {
    Canvas(modifier) {
        val n = text.length.coerceAtLeast(1)
        val gap = size.height * 0.12f
        val cellW = ((size.width - gap * (n - 1)) / n).coerceAtMost(size.height * 0.6f)
        val total = cellW * n + gap * (n - 1)
        val x0 = (size.width - total) / 2f
        text.forEachIndexed { i, ch -> drawDigit(ch, x0 + i * (cellW + gap), 0f, cellW, size.height, color) }
    }
}

private fun DrawScope.drawDigit(ch: Char, x: Float, y: Float, w: Float, h: Float, color: Color) {
    val t = w * 0.17f
    val on = SEGS[ch] ?: ""
    fun seg(id: Char, horizontal: Boolean, sx: Float, sy: Float, len: Float) {
        drawSeg(horizontal, x + sx, y + sy, len, t, if (id in on) color else color.copy(alpha = 0.10f))
    }
    val hl = w - 1.2f * t
    val vl = h / 2f - 0.7f * t
    seg('a', true, 0.6f * t, 0f, hl)
    seg('g', true, 0.6f * t, (h - t) / 2f, hl)
    seg('d', true, 0.6f * t, h - t, hl)
    seg('f', false, 0f, 0.6f * t, vl)
    seg('b', false, w - t, 0.6f * t, vl)
    seg('e', false, 0f, h / 2f + 0.1f * t, vl)
    seg('c', false, w - t, h / 2f + 0.1f * t, vl)
}

private fun DrawScope.drawSeg(horizontal: Boolean, x: Float, y: Float, len: Float, t: Float, color: Color) {
    val p = Path()
    if (horizontal) {
        p.moveTo(x, y + t / 2); p.lineTo(x + t / 2, y); p.lineTo(x + len - t / 2, y)
        p.lineTo(x + len, y + t / 2); p.lineTo(x + len - t / 2, y + t); p.lineTo(x + t / 2, y + t)
    } else {
        p.moveTo(x + t / 2, y); p.lineTo(x + t, y + t / 2); p.lineTo(x + t, y + len - t / 2)
        p.lineTo(x + t / 2, y + len); p.lineTo(x, y + len - t / 2); p.lineTo(x, y + t / 2)
    }
    p.close()
    drawPath(p, color)
}
