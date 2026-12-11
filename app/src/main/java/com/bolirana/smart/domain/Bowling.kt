package com.bolirana.smart.domain

import com.bolirana.smart.data.AdminSettings
import com.bolirana.smart.util.Constants

/** Bolibolos: un intento = 3 esferas; una entrada (turno) = hasta 2 intentos. Puntaje de boliche estándar. */
data class Bowl(val rolls: List<Int> = emptyList(), val balls: Int = 0, val pins: Int = 0)

object Bowling {
    /** frame = entrada actual (1..10); standing = pinos en pie; first = es el primer intento de un set de pinos. */
    data class Info(val frame: Int, val finished: Boolean, val standing: Int, val first: Boolean)

    fun info(rolls: List<Int>): Info {
        var i = 0
        for (frame in 1..9) {
            if (i >= rolls.size) return Info(frame, false, 10, true)
            if (rolls[i] == 10) i++
            else {
                if (i + 1 >= rolls.size) return Info(frame, false, 10 - rolls[i], false)
                i += 2
            }
        }
        val r = rolls.drop(i)
        return when {
            r.isEmpty() -> Info(10, false, 10, true)
            r.size == 1 -> if (r[0] == 10) Info(10, false, 10, true) else Info(10, false, 10 - r[0], false)
            r.size == 2 -> when {
                r[0] == 10 -> if (r[1] == 10) Info(10, false, 10, true) else Info(10, false, 10 - r[1], false)
                r[0] + r[1] == 10 -> Info(10, false, 10, true)
                else -> Info(10, true, 0, false)
            }
            else -> Info(10, true, 0, false)
        }
    }

    /** Puntaje con las entradas ya resueltas (strike/spare esperan sus bonos). */
    fun score(rolls: List<Int>): Int {
        var total = 0
        var i = 0
        for (frame in 1..10) {
            if (i >= rolls.size) break
            if (frame < 10) {
                if (rolls[i] == 10) {
                    if (i + 2 < rolls.size) total += 10 + rolls[i + 1] + rolls[i + 2] else break
                    i++
                } else {
                    if (i + 1 >= rolls.size) break
                    val s = rolls[i] + rolls[i + 1]
                    if (s == 10) { if (i + 2 < rolls.size) total += 10 + rolls[i + 2] else break } else total += s
                    i += 2
                }
            } else {
                total += rolls.drop(i).sum()
            }
        }
        return total
    }

    /** Pinos que tumba cada hueco. Rana grande y hueco central (ranas pequeñas) = strike. */
    fun pinsFor(code: Char, a: AdminSettings): Int = when (code) {
        'R', 'r' -> 10
        'B' -> 7
        'U' -> 5
        else -> (a.holePoints.getOrElse(Constants.SCORE_HOLES.indexOf(code)) { 30 } / 30).coerceIn(1, 9)
    }
}
