package com.bolirana.smart.domain

import com.bolirana.smart.data.AdminSettings
import com.bolirana.smart.data.GameMode
import com.bolirana.smart.util.Constants

/** Qué opciones de la pantalla de configuración aplican a cada modalidad. */
object ModeRules {
    fun usesMonona(m: GameMode) = m == GameMode.CLASICA
    fun usesGallo(m: GameMode) = m == GameMode.CLASICA
    fun usesTurn(m: GameMode) = m in setOf(GameMode.CLASICA, GameMode.RANASOS, GameMode.CAMPEONATO, GameMode.VEINTIUNO, GameMode.BOLITEJO)
    fun usesBlanq(m: GameMode) = m in setOf(GameMode.CLASICA, GameMode.RANASOS, GameMode.CAMPEONATO, GameMode.GUERRA)
    /** Estas modalidades siempre juegan las 6 bolas seguidas. */
    fun forcedSeguidos(m: GameMode) = m in setOf(GameMode.BOLIBOLOS, GameMode.GUERRA, GameMode.ESCALERA)

    fun defaultTarget(m: GameMode) = when (m) {
        GameMode.CLASICA, GameMode.RANASOS -> 1000
        GameMode.CAMPEONATO -> 500
        GameMode.VEINTIUNO, GameMode.BOLITEJO -> 21
        GameMode.GUERRA -> 5
        GameMode.BOLIBOLOS -> 10
        GameMode.ESCALERA -> 12
    }

    private fun holeIndex(code: Char) = Constants.SCORE_HOLES.indexOf(code)

    /** Modo 21: valores reducidos para que el puntaje suba poco a poco (se multiplican por la escala 1/10/100). */
    fun value21(code: Char, a: AdminSettings): Int = when (code) {
        'R' -> 5; 'r' -> 3; 'B' -> 4; 'U' -> 2
        else -> maxOf(1, (a.holePoints.getOrElse(holeIndex(code)) { 50 }) / 50)
    }

    /** Bolitejo: Mano 1, Mecha 3, Embocinada (rana) 6. Rana + Botella en la misma ronda = Moñona (6+3 = 9). */
    fun valueTejo(code: Char, a: AdminSettings): Int = when (code) {
        'R' -> 6
        'r', 'B', 'U' -> 3
        else -> if ((a.holePoints.getOrElse(holeIndex(code)) { 50 }) <= 50) 1 else 3
    }

    /** Escalera: huecos de menor a mayor valor, luego la botella y cierra con la rana grande. */
    fun ladderOf(a: AdminSettings): List<Char> {
        val holes = Constants.SCORE_HOLES.indices
            .sortedWith(compareBy({ a.holePoints.getOrElse(it) { 0 } }, { it }))
            .map { Constants.SCORE_HOLES[it] }
        return holes + 'B' + 'R'
    }
}
