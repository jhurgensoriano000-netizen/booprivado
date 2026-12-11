package com.bolirana.smart.util

object Constants {
    const val BAUD_RATE = 9600
    const val DEBOUNCE_MS = 200L        // antirrebote en Android para huecos/moneda/blanco
    const val BUTTON_GAP_MS = 400L      // si no llega 'N'/'E' en este tiempo, se considera soltado
    const val UNDO_HOLD_MS = 3000L      // N largo: deshacer último tiro
    const val FORCE_TURN_HOLD_MS = 2000L // E largo: forzar cambio de turno
    const val ADMIN_COMBO_MS = 5000L    // N + E juntos: menú admin
    const val HOLE_CODES = "RrBUACDFGHIJKL" // posición+1 = número de hueco (1..14)
    const val SCORE_HOLES = "ACDFGHIJKL"    // huecos 5..14 con puntaje configurable
    const val PUBLICITY_VIDEO_AUDIO = false  // videos de publicidad con sonido
    const val ANIMATION_VIDEO_AUDIO = false  // videos .mp4 de animaciones con sonido
    const val ANIM_MS = 3200L                // duración en pantalla de una animación del usuario
    const val ENABLE_KEYBOARD_DEBUG = true  // teclado USB/control remoto simulan el Arduino
}
