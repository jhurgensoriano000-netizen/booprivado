package com.bolirana.smart.serial

import com.bolirana.smart.util.Constants

sealed interface GameEvent {
    data class Hole(val index: Int, val code: Char) : GameEvent
    data object Coin : GameEvent
    data object Blank : GameEvent
    data object NavShort : GameEvent
    data object AcceptShort : GameEvent
    data object UndoLong : GameEvent        // N sostenido 3 s
    data object ForceTurnLong : GameEvent   // E sostenido 2 s
    data object AdminCombo : GameEvent      // N + E sostenidos 5 s

    companion object {
        fun fromChar(c: Char): GameEvent? = when (c) {
            'M' -> Coin
            '0' -> Blank
            else -> Constants.HOLE_CODES.indexOf(c).takeIf { it >= 0 }?.let { Hole(it + 1, c) }
        }
    }
}
