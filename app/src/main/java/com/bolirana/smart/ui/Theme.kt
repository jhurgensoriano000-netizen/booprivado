package com.bolirana.smart.ui

import androidx.compose.ui.graphics.Color

object Pal {
    val Neon = Color(0xFF39FF14)
    val Gold = Color(0xFFFFC107)
    val Cyan = Color(0xFF4DD0E1)
    val BlueA = Color(0xFF0D1B6B)
    val BlueB = Color(0xFF1A3BA8)
    val RedA = Color(0xFFD32F2F)
    val RedB = Color(0xFFFF5722)
    val Panel = Color(0x99000A33)
}

private val PLAYER_COLORS = listOf(
    0xFF4CAF50, 0xFFFF9800, 0xFF03A9F4, 0xFFE91E63,
    0xFF9C27B0, 0xFFFFEB3B, 0xFF00BCD4, 0xFFFF5252
)

fun playerColor(i: Int): Color = Color(PLAYER_COLORS[i % PLAYER_COLORS.size])
