package com.bolirana.smart.data

import android.content.Context

class SettingsStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("bolirana_settings", Context.MODE_PRIVATE)

    fun loadConfig(): GameConfig {
        val d = GameConfig()
        return GameConfig(
            mode = runCatching { GameMode.valueOf(sp.getString("mode", d.mode.name)!!) }.getOrDefault(d.mode),
            teamSize = sp.getInt("teamSize", d.teamSize),
            players = sp.getInt("players", d.players).coerceIn(2, 48),
            target = sp.getInt("target", d.target),
            turnMode = runCatching { TurnMode.valueOf(sp.getString("turn", d.turnMode.name)!!) }.getOrDefault(d.turnMode),
            monona = sp.getBoolean("monona", d.monona),
            blanqueada = sp.getBoolean("blanqueada", d.blanqueada),
            galloTapado = sp.getBoolean("gallo", d.galloTapado),
            voice = sp.getString("voice", d.voice) ?: d.voice
        )
    }

    fun saveConfig(c: GameConfig) {
        sp.edit()
            .putString("mode", c.mode.name).putInt("teamSize", c.teamSize)
            .putInt("players", c.players).putInt("target", c.target)
            .putString("turn", c.turnMode.name)
            .putBoolean("monona", c.monona).putBoolean("blanqueada", c.blanqueada)
            .putBoolean("gallo", c.galloTapado).putString("voice", c.voice)
            .apply()
    }

    fun loadAdmin(): AdminSettings {
        val d = AdminSettings()
        fun ints(key: String, def: List<Int>, size: Int? = null): List<Int> =
            sp.getString(key, null)?.split(",")?.mapNotNull { it.trim().toIntOrNull() }
                ?.takeIf { it.isNotEmpty() && (size == null || it.size == size) } ?: def
        return AdminSettings(
            holePoints = ints("holes", d.holePoints, 10),
            ranaGrande = sp.getInt("ranaG", d.ranaGrande),
            ranaPequena = sp.getInt("ranaP", d.ranaPequena),
            botella = sp.getInt("botella", d.botella),
            ruletaOptions = ints("ruleta", d.ruletaOptions),
            blanqueadaPenalty = sp.getInt("penalty", d.blanqueadaPenalty),
            exactRule = sp.getBoolean("exact", d.exactRule),
            highScore = sp.getInt("high", d.highScore),
            marquee = sp.getString("marquee", d.marquee) ?: d.marquee,
            ledPreset = runCatching { LedPreset.valueOf(sp.getString("led", d.ledPreset.name)!!) }.getOrDefault(d.ledPreset),
            pin = sp.getString("pin", d.pin) ?: d.pin,
            musicVolume = sp.getInt("musicVol", d.musicVolume),
            voiceVolume = sp.getInt("voiceVol", d.voiceVolume),
            billingMode = runCatching { BillingMode.valueOf(sp.getString("billing", d.billingMode.name)!!) }.getOrDefault(d.billingMode),
            coinValue = sp.getInt("coinValue", d.coinValue),
            minutesPerCoin = sp.getInt("minCoin", d.minutesPerCoin),
            warnSeconds = sp.getInt("warnSec", d.warnSeconds),
            costPerGame = sp.getInt("cost", d.costPerGame),
            beerEvery = sp.getInt("beerEvery", d.beerEvery),
            allowMonona = sp.getBoolean("allowMonona", d.allowMonona),
            allowBlanqueada = sp.getBoolean("allowBlanq", d.allowBlanqueada),
            allowGallo = sp.getBoolean("allowGallo", d.allowGallo),
            nameScreen = sp.getBoolean("nameScreen", d.nameScreen),
            webcam = sp.getBoolean("webcam", d.webcam),
            enabledModes = sp.getString("modes", null)?.split(",")
                ?.mapNotNull { runCatching { GameMode.valueOf(it) }.getOrNull() }?.toSet()
                ?.plus(GameMode.CLASICA) ?: d.enabledModes,
            bustCheckpoint = sp.getBoolean("bust", d.bustCheckpoint),
            ranasosBotellas = sp.getBoolean("ranBot", d.ranasosBotellas)
        )
    }

    fun saveAdmin(a: AdminSettings) {
        sp.edit()
            .putString("holes", a.holePoints.joinToString(","))
            .putInt("ranaG", a.ranaGrande).putInt("ranaP", a.ranaPequena).putInt("botella", a.botella)
            .putString("ruleta", a.ruletaOptions.joinToString(","))
            .putInt("penalty", a.blanqueadaPenalty).putBoolean("exact", a.exactRule)
            .putInt("high", a.highScore).putString("marquee", a.marquee)
            .putString("led", a.ledPreset.name).putString("pin", a.pin)
            .putInt("musicVol", a.musicVolume).putInt("voiceVol", a.voiceVolume)
            .putString("billing", a.billingMode.name).putInt("coinValue", a.coinValue)
            .putInt("minCoin", a.minutesPerCoin).putInt("warnSec", a.warnSeconds)
            .putInt("cost", a.costPerGame).putInt("beerEvery", a.beerEvery)
            .putBoolean("allowMonona", a.allowMonona).putBoolean("allowBlanq", a.allowBlanqueada)
            .putBoolean("allowGallo", a.allowGallo).putBoolean("nameScreen", a.nameScreen)
            .putBoolean("webcam", a.webcam).putString("modes", a.enabledModes.joinToString(",") { it.name })
            .putBoolean("bust", a.bustCheckpoint).putBoolean("ranBot", a.ranasosBotellas)
            .apply()
    }
}
