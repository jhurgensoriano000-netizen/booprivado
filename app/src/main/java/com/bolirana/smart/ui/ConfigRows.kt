package com.bolirana.smart.ui

import com.bolirana.smart.data.AdminSettings
import com.bolirana.smart.data.GameConfig
import com.bolirana.smart.data.GameMode
import com.bolirana.smart.domain.ModeRules

/** Filas (etiqueta, valor) de la pantalla de configuración según la modalidad elegida. */
fun configRows(c: GameConfig, a: AdminSettings): List<Pair<String, String>> {
    val m = c.mode
    val targetRow = when (m) {
        GameMode.CLASICA, GameMode.RANASOS, GameMode.BOLITEJO -> "A CUANTOS PUNTOS" to c.target.toString()
        GameMode.CAMPEONATO -> "PUNTOS POR DUELO" to c.target.toString()
        GameMode.VEINTIUNO -> "ESCALA (META EXACTA)" to c.target.toString()
        GameMode.GUERRA -> "VIDAS" to c.target.toString()
        GameMode.BOLIBOLOS -> "ENTRADAS" to "10"
        GameMode.ESCALERA -> "ESCALONES" to "12"
    }
    fun flag(applies: Boolean, allowed: Boolean, on: Boolean, yes: String, no: String) =
        if (!applies) "NO APLICA" else if (!allowed) "NO DISPONIBLE" else if (on) yes else no
    return listOf(
        "TIPO DE JUEGO" to "BOLIRANA · " + teamLabel(c.teamSize),
        "MODO DE JUEGO" to m.label,
        "NUMERO DE JUGADORES" to if (c.teamSize > 1) "${c.players} (${c.players / c.teamSize} EQUIPOS)" else c.players.toString(),
        targetRow,
        "MOÑONA" to flag(ModeRules.usesMonona(m), a.allowMonona, c.monona, "ACTIVADA", "DESACTIVADA"),
        "MODO DE TURNO" to if (ModeRules.usesTurn(m)) c.turnMode.label else "AUTOMÁTICO",
        "BLANQUEO" to flag(ModeRules.usesBlanq(m), a.allowBlanqueada, c.blanqueada, "ACTIVADO", "DESACTIVADO"),
        "CON GALLO TAPAO" to flag(ModeRules.usesGallo(m) && c.teamSize == 1, a.allowGallo, c.galloTapado, "ACTIVADO", "DESACTIVADO"),
        "TIPO DE VOZ" to c.voice,
        "EMPEZAR EL JUEGO" to ""
    )
}

fun teamLabel(t: Int): String = when (t) {
    1 -> "INDIVIDUALES"
    2 -> "PAREJAS"
    3 -> "TRÍOS"
    else -> "EQUIPOS DE $t"
}
