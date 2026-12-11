package com.bolirana.smart.serial

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.SystemClock
import com.bolirana.smart.util.Constants
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.hoho.android.usbserial.util.SerialInputOutputManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Conexión USB-serial con reconexión automática (escaneo cada 2 s). */
class UsbSerialManager(private val ctx: Context, private val scope: CoroutineScope) {

    private val usb = ctx.getSystemService(Context.USB_SERVICE) as UsbManager

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    /** Caracteres sueltos válidos (líneas de 1 carácter). */
    private val _incoming = MutableSharedFlow<Char>(extraBufferCapacity = 256)
    val incoming: SharedFlow<Char> = _incoming.asSharedFlow()

    /** Todas las líneas recibidas (para el Monitor Serial de la Fase 3). */
    private val _lines = MutableSharedFlow<String>(extraBufferCapacity = 256)
    val lines: SharedFlow<String> = _lines.asSharedFlow()

    var onConnected: (() -> Unit)? = null

    @Volatile private var port: UsbSerialPort? = null
    private var io: SerialInputOutputManager? = null
    private val buf = StringBuilder()
    private val writeLock = Any()
    private var lastPermissionRequest = 0L
    private var loop: Job? = null

    private val listener = object : SerialInputOutputManager.Listener {
        override fun onNewData(data: ByteArray) = handleBytes(data)
        override fun onRunError(e: Exception) = disconnect()
    }

    fun start() {
        if (loop?.isActive == true) return
        loop = scope.launch(Dispatchers.IO) {
            while (isActive) {
                try { tick() } catch (e: Exception) { disconnect() }
                delay(2000)
            }
        }
    }

    fun stop() {
        loop?.cancel()
        disconnect()
    }

    private fun tick() {
        val p = port
        if (p != null) {
            if (!usb.deviceList.containsValue(p.driver.device)) disconnect()
            return
        }
        val driver = UsbSerialProber.getDefaultProber().findAllDrivers(usb).firstOrNull() ?: return
        if (!usb.hasPermission(driver.device)) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastPermissionRequest > 30_000) {
                lastPermissionRequest = now
                requestPermission(driver.device)
            }
            return
        }
        connect(driver)
    }

    private fun requestPermission(device: UsbDevice) {
        val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val pi = PendingIntent.getBroadcast(
            ctx, 0, Intent("com.bolirana.smart.USB_PERMISSION").setPackage(ctx.packageName), flags
        )
        usb.requestPermission(device, pi)
    }

    private fun connect(driver: UsbSerialDriver) {
        val conn = usb.openDevice(driver.device) ?: return
        val p = driver.ports[0]
        try {
            p.open(conn)
            p.setParameters(Constants.BAUD_RATE, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
            try { p.setDTR(true); p.setRTS(true) } catch (e: Exception) { /* algunos chips no lo soportan */ }
        } catch (e: Exception) {
            try { p.close() } catch (e2: Exception) { }
            return
        }
        port = p
        buf.setLength(0)
        io = SerialInputOutputManager(p, listener).also { it.start() }
        _connected.value = true
        // El Arduino Uno se reinicia al abrir el puerto; esperar antes de enviar el LED base
        scope.launch { delay(2500); onConnected?.invoke() }
    }

    private fun disconnect() {
        io?.stop()
        io = null
        try { port?.close() } catch (e: Exception) { }
        port = null
        _connected.value = false
    }

    private fun handleBytes(data: ByteArray) {
        for (b in data) {
            val ch = (b.toInt() and 0xFF).toChar()
            if (ch == '\n') {
                val line = buf.toString().trim()
                buf.setLength(0)
                if (line.isNotEmpty()) {
                    _lines.tryEmit(line)
                    if (line.length == 1) _incoming.tryEmit(line[0])   // "READY" y similares se ignoran
                }
            } else if (buf.length < 64) {
                buf.append(ch)
            }
        }
    }

    fun send(cmd: String) {
        val p = port ?: return
        scope.launch(Dispatchers.IO) {
            try {
                synchronized(writeLock) { p.write((cmd + "\n").toByteArray(), 1000) }
            } catch (e: Exception) {
                disconnect()
            }
        }
    }
}
