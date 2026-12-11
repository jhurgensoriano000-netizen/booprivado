package com.bolirana.smart.data

import com.bolirana.smart.serial.LedMode

enum class GameMode(val label: String) {
    CLASICA("NORMAL"),
    VEINTIUNO("21"),
    BOLITEJO("BOLITEJO"),
    BOLIBOLOS("BOLIBOLOS"),
    RANASOS("RANASOS"),
    GUERRA("GUERRA"),
    ESCALERA("ESCALERA"),
    CAMPEONATO("CAMPEONATO")
}

enum class TurnMode(val label: String) {
    INTERCALADOS("Lanzar Intercalados"),   // 1 bola por turno, rotando
    SEGUIDOS("Lanzar Seguidos")            // las 6 bolas seguidas
}

data class GameConfig(
    val mode: GameMode = GameMode.CLASICA,
    val teamSize: Int = 1,        // 1 = individuales, 2 = parejas, 3 = tríos, 4/6 = equipos
    val players: Int = 2,
    val target: Int = 1000,
    val turnMode: TurnMode = TurnMode.INTERCALADOS,
    val monona: Boolean = false,
    val blanqueada: Boolean = true,
    val galloTapado: Boolean = false,
    val voice: String = "NORMAL"
)

enum class BillingMode(val label: String) {
    LIBRE("MODO LIBRE"),
    CREDITOS("POR CRÉDITOS"),
    TIEMPO("POR TIEMPO")
}

enum class LedPreset(val mode: LedMode?) {
    REACTIVO(null),
    AZUL(LedMode.COLOR_AZUL),
    VERDE(LedMode.COLOR_VERDE),
    ROJO(LedMode.COLOR_ROJO),
    MORADO(LedMode.COLOR_MORADO),
    APAGADO(LedMode.APAGADO)
}

/** Valores del menú de administrador (la UI de edición llega en la Fase 3). */
data class AdminSettings(
    // Huecos 5..14 en el orden A,C,D,F,G,H,I,J,K,L
    val holePoints: List<Int> = listOf(150, 150, 40, 40, 50, 30, 30, 50, 100, 100),
    val ranaGrande: Int = 500,
    val ranaPequena: Int = 250,
    val botella: Int = 750,
    val ruletaOptions: List<Int> = listOf(100, 200, 300, 500),
    val blanqueadaPenalty: Int = 100,
    val exactRule: Boolean = false,       // si se pasa de la meta, devuelve los puntos del turno
    val highScore: Int = 200,             // desde aquí cuenta como "puntaje alto"
    val marquee: String = "BOLIRANA CON SISTEMA SMART, BIENVENIDO - PUBLIQUE EL NOMBRE DE SU NEGOCIO AQUÍ",
    val ledPreset: LedPreset = LedPreset.REACTIVO,
    val pin: String = "1234",
    val musicVolume: Int = 50,   // 0..100
    val voiceVolume: Int = 100,  // 0..100
    // Cobro
    val billingMode: BillingMode = BillingMode.LIBRE,
    val coinValue: Int = 1000,       // dinero que representa cada moneda (para la caja)
    val minutesPerCoin: Int = 10,    // modo por tiempo
    val warnSeconds: Int = 150,      // aviso previo (2:30 por defecto)
    val costPerGame: Int = 1,        // créditos por partida (cada moneda = 1 crédito)
    val beerEvery: Int = 0,          // sorteo de premio cada X partidas (0 = desactivado, 1..13)
    // Modalidades habilitadas
    val allowMonona: Boolean = true,
    val allowBlanqueada: Boolean = true,
    val allowGallo: Boolean = true,
    val nameScreen: Boolean = false, // pantalla de nombres/avatares
    val webcam: Boolean = false,     // permite tomar foto con webcam USB en esa pantalla
    val enabledModes: Set<GameMode> = GameMode.values().toSet(),
    val bustCheckpoint: Boolean = false,   // modo 21: al estallar vuelve a 15 (en vez de 0)
    val ranasosBotellas: Boolean = false   // Ranasos: las botellas también suman
)
