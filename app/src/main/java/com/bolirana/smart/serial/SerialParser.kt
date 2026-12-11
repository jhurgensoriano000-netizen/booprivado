package com.bolirana.smart.serial

import android.os.SystemClock
import com.bolirana.smart.util.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Convierte caracteres del Arduino en eventos de juego.
 *  - Huecos / moneda / blanco: antirrebote de 200 ms por carácter.
 *  - Botones 'N' y 'E': el Arduino los reenvía cada ~150 ms mientras están presionados.
 *    Aquí se mide la duración de esa ráfaga para distinguir pulsación corta / larga / combo.
 */
class SerialParser(scope: CoroutineScope, private val emit: (GameEvent) -> Unit) {

    private class Burst(val start: Long, var last: Long) {
        var fired = false
        var overlapped = false
    }

    private val lock = Any()
    private val lastSeen = HashMap<Char, Long>()
    private val bursts = HashMap<Char, Burst>()

    init {
        scope.launch {
            while (isActive) {
                delay(50)
                tick()
            }
        }
    }

    fun feed(c: Char) {
        val now = SystemClock.elapsedRealtime()
        if (c == 'N' || c == 'E') {
            synchronized(lock) {
                val b = bursts[c]
                if (b == null) bursts[c] = Burst(now, now) else b.last = now
            }
            return
        }
        synchronized(lock) {
            val prev = lastSeen[c]
            if (prev != null && now - prev < Constants.DEBOUNCE_MS) return
            lastSeen[c] = now
        }
        GameEvent.fromChar(c)?.let(emit)
    }

    private fun tick() {
        val out = ArrayList<GameEvent>()
        synchronized(lock) {
            val now = SystemClock.elapsedRealtime()
            val n = bursts['N']
            val e = bursts['E']
            if (n != null && e != null) {
                n.overlapped = true
                e.overlapped = true
                if (!n.fired && !e.fired && now - maxOf(n.start, e.start) >= Constants.ADMIN_COMBO_MS) {
                    n.fired = true; e.fired = true
                    out += GameEvent.AdminCombo
                }
            } else {
                if (n != null && !n.fired && !n.overlapped && now - n.start >= Constants.UNDO_HOLD_MS) {
                    n.fired = true; out += GameEvent.UndoLong
                }
                if (e != null && !e.fired && !e.overlapped && now - e.start >= Constants.FORCE_TURN_HOLD_MS) {
                    e.fired = true; out += GameEvent.ForceTurnLong
                }
            }
            val iter = bursts.entries.iterator()
            while (iter.hasNext()) {
                val entry = iter.next()
                val b = entry.value
                if (now - b.last > Constants.BUTTON_GAP_MS) {
                    if (!b.fired && !b.overlapped) {
                        out += if (entry.key == 'N') GameEvent.NavShort else GameEvent.AcceptShort
                    }
                    iter.remove()
                }
            }
        }
        out.forEach(emit)
    }
}
