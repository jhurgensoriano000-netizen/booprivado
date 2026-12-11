package com.bolirana.smart.data

import android.content.Context

/** Contabilidad y estado de cobro persistentes (sobreviven a cortes de luz). */
class AuditStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("bolirana_audit", Context.MODE_PRIVATE)

    var coins: Int
        get() = sp.getInt("coins", 0)
        set(v) { sp.edit().putInt("coins", v).apply() }
    var money: Long
        get() = sp.getLong("money", 0L)
        set(v) { sp.edit().putLong("money", v).apply() }
    var games: Int
        get() = sp.getInt("games", 0)
        set(v) { sp.edit().putInt("games", v).apply() }
    var beers: Int
        get() = sp.getInt("beers", 0)
        set(v) { sp.edit().putInt("beers", v).apply() }

    // Ciclo del sorteo
    var beerCount: Int
        get() = sp.getInt("beerCount", 0)
        set(v) { sp.edit().putInt("beerCount", v).apply() }
    var beerTarget: Int
        get() = sp.getInt("beerTarget", 0)
        set(v) { sp.edit().putInt("beerTarget", v).apply() }

    // Estado de cobro
    var credits: Int
        get() = sp.getInt("credits", 0)
        set(v) { sp.edit().putInt("credits", v).apply() }
    var remaining: Int
        get() = sp.getInt("remaining", 0)
        set(v) { sp.edit().putInt("remaining", v).apply() }

    fun addCoin(value: Int) {
        coins = coins + 1
        money = money + value
    }

    /** Reinicia la contabilidad (no toca créditos ni tiempo pendientes). */
    fun resetAudit() {
        coins = 0; money = 0L; games = 0; beers = 0
    }
}
