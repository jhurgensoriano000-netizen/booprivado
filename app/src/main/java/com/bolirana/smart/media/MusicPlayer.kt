package com.bolirana.smart.media

import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

/** Música de fondo en bucle continuo con "ducking" (baja el volumen cuando suena una voz o fanfarria). */
class MusicPlayer(private val scope: CoroutineScope) {

    private var mp: MediaPlayer? = null
    private var files: List<File> = emptyList()
    private var idx = 0
    private var errors = 0
    private var duckFactor = 1f
    private var duckRefs = 0
    private var rampJob: Job? = null

    var baseVolume: Float = 0.5f
        set(v) { field = v.coerceIn(0f, 1f); applyVolume() }

    fun setPlaylist(list: List<File>) {
        if (list == files) return
        files = list
        idx = 0
        errors = 0
        stopCurrent()
        if (files.isNotEmpty()) startCurrent()
    }

    private fun startCurrent() {
        val f = files.getOrNull(idx) ?: return
        val p = MediaPlayer()
        mp = p
        try {
            p.setDataSource(f.absolutePath)
            p.isLooping = files.size == 1
            p.setOnPreparedListener { errors = 0; applyVolume(); it.start() }
            p.setOnCompletionListener {
                if (files.size > 1) { idx = (idx + 1) % files.size; stopCurrent(); startCurrent() }
            }
            p.setOnErrorListener { _, _, _ -> onError(); true }
            p.prepareAsync()
        } catch (e: Exception) {
            onError()
        }
    }

    private fun onError() {
        errors++
        stopCurrent()
        if (files.isNotEmpty() && errors <= files.size) {
            idx = (idx + 1) % files.size
            scope.launch { delay(500); if (mp == null && files.isNotEmpty()) startCurrent() }
        }
    }

    private fun stopCurrent() {
        mp?.let {
            try { it.setOnCompletionListener(null); it.setOnErrorListener(null); it.release() } catch (e: Exception) { }
        }
        mp = null
    }

    private fun applyVolume() {
        val v = baseVolume * duckFactor
        try { mp?.setVolume(v, v) } catch (e: Exception) { }
    }

    fun duckStart() { duckRefs++; ramp() }
    fun duckEnd() { duckRefs = (duckRefs - 1).coerceAtLeast(0); ramp() }

    private fun ramp() {
        rampJob?.cancel()
        val target = if (duckRefs > 0) 0.22f else 1f
        rampJob = scope.launch {
            while (abs(duckFactor - target) > 0.01f) {
                duckFactor += if (target > duckFactor) 0.06f else -0.1f
                applyVolume()
                delay(40)
            }
            duckFactor = target
            applyVolume()
        }
    }

    fun release() {
        rampJob?.cancel()
        files = emptyList()
        stopCurrent()
    }
}
