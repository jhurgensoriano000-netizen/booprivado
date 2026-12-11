package com.bolirana.smart.domain

import com.bolirana.smart.data.AdminSettings
import com.bolirana.smart.data.AuditStore
import com.bolirana.smart.data.BillingMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class BillingEvent { TIME_WARNING, TIME_UP }

/**
 * Libre: sin cobro.
 * Créditos: cada moneda = 1 crédito; la partida cuesta [AdminSettings.costPerGame] y se descuenta al terminar.
 * Tiempo: cada moneda suma minutos a una cuenta regresiva continua; la moneda suma aunque el tiempo ya haya llegado a 0.
 */
class BillingManager(
    scope: CoroutineScope,
    private val audit: AuditStore,
    private val admin: () -> AdminSettings
) {
    companion object {
        fun canStart(a: AdminSettings, credits: Int, remaining: Int): Boolean = when (a.billingMode) {
            BillingMode.LIBRE -> true
            BillingMode.CREDITOS -> credits >= a.costPerGame
            BillingMode.TIEMPO -> remaining > 0
        }
    }

    private val _credits = MutableStateFlow(audit.credits)
    val credits: StateFlow<Int> = _credits.asStateFlow()
    private val _remaining = MutableStateFlow(audit.remaining)
    val remaining: StateFlow<Int> = _remaining.asStateFlow()
    private val _events = MutableSharedFlow<BillingEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<BillingEvent> = _events.asSharedFlow()

    /** true mientras el menú de administrador está abierto: el tiempo se congela. */
    @Volatile var paused = false
    private var warned = false

    init {
        scope.launch {
            while (isActive) {
                delay(1000)
                tick()
            }
        }
    }

    private fun tick() {
        val a = admin()
        if (a.billingMode != BillingMode.TIEMPO || paused) return
        val r = _remaining.value
        if (r <= 0) return
        val n = r - 1
        _remaining.value = n
        if (n % 5 == 0 || n == 0) audit.remaining = n
        if (n == a.warnSeconds && !warned) { warned = true; _events.tryEmit(BillingEvent.TIME_WARNING) }
        if (n == 0) { warned = false; _events.tryEmit(BillingEvent.TIME_UP) }
    }

    /** @return true si la moneda se contó (en modo libre se ignora). */
    fun onCoin(): Boolean {
        val a = admin()
        when (a.billingMode) {
            BillingMode.LIBRE -> return false
            BillingMode.CREDITOS -> {
                _credits.value = _credits.value + 1
                audit.credits = _credits.value
            }
            BillingMode.TIEMPO -> {
                _remaining.value = _remaining.value + a.minutesPerCoin * 60
                audit.remaining = _remaining.value
                if (_remaining.value > a.warnSeconds) warned = false
            }
        }
        audit.addCoin(a.coinValue)
        return true
    }

    fun canStart(): Boolean = canStart(admin(), _credits.value, _remaining.value)

    fun isExpired(): Boolean = admin().billingMode == BillingMode.TIEMPO && _remaining.value <= 0

    /** Se llama una vez por partida, al terminar. */
    fun chargeGame() {
        val a = admin()
        if (a.billingMode == BillingMode.CREDITOS) {
            _credits.value = (_credits.value - a.costPerGame).coerceAtLeast(0)
            audit.credits = _credits.value
        }
    }
}
