package com.bolirana.smart.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.Locale

/**
 * Voces y efectos:
 *  - Voces/fanfarrias con MediaPlayer (suenan COMPLETAS, en cola, sin cortarse).
 *  - SoundPool para efectos instantáneos (carpeta Efectos/).
 *  - Si falta el archivo: TextToSpeech en español + tonos arcade.
 * Todos los métodos se llaman desde el hilo principal.
 */
class SoundEngine(
    private val ctx: Context,
    private val media: MediaAssetManager,
    private val music: MusicPlayer
) {
    companion object {
        val DEFAULT_TTS = mapOf(
            "bienvenida" to "¡Bienvenidos a la bolirana!",
            "moneda_insertada" to "¡Moneda insertada!",
            "inserte_moneda" to "Inserte moneda para jugar",
            "fallaste" to "¡Fallaste!",
            "blanco" to "¡Fallaste!",
            "blanqueada" to "¡Blanqueada!",
            "game_over" to "¡Juego terminado!",
            "tiempo_agotado" to "¡Se acabó el tiempo!",
            "alerta_tiempo" to "¡Atención, se acaba el tiempo!",
            "cambio_turno" to "¡Cambio de jugador!",
            "monona" to "¡Moñona!",
            "ganador" to "¡Tenemos ganador!",
            "premio_cerveza" to "¡Ganaste una cerveza!",
            "estallaste" to "¡Estallaste!",
            "media_monona" to "¡Media moñona!",
            "vida_perdida" to "¡Pierde una vida!",
            "eliminado" to "¡Eliminado!",
            "escalon" to "¡Sube un escalón!"
        )
    }

    var pack: String = "NORMAL"
    var voiceVolume: Float = 1f

    private data class Item(val file: File?, val text: String?, val important: Boolean)

    private val handler = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<Item>()
    private var busy = false
    private var ducked = false
    private var voicePlayer: MediaPlayer? = null
    private var timeout: Runnable? = null

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var uid = 0
    private var currentUtterance = ""

    private var tone: ToneGenerator? = null
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        ).build()
    private val effectIds = HashMap<String, Int>()
    private var loadedEffects: Map<String, File> = emptyMap()

    init {
        try { tone = ToneGenerator(AudioManager.STREAM_MUSIC, 70) } catch (e: Exception) { }
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(ctx) { status ->
            val t = tts ?: return@TextToSpeech
            if (status != TextToSpeech.SUCCESS) return@TextToSpeech
            var r = t.setLanguage(Locale("es", "MX"))
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                r = t.setLanguage(Locale("es", "ES"))
            }
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return@TextToSpeech
            t.setPitch(1.15f)
            t.setSpeechRate(1.05f)
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { handler.post { if (utteranceId == currentUtterance) finish() } }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { handler.post { if (utteranceId == currentUtterance) finish() } }
            })
            ttsReady = true
        }
    }

    // ------------------------------------------------------------------ voces

    /**
     * Reproduce la voz de un evento: archivo del paquete (si hay varios, al azar) o TextToSpeech.
     * [important] = no se descarta cuando llegan tiros rápidos. [interrupt] = corta lo que suene.
     */
    fun play(
        event: String,
        text: String? = DEFAULT_TTS[event],
        alt: List<String> = emptyList(),
        important: Boolean = false,
        interrupt: Boolean = false
    ) {
        val file = media.voiceFiles(pack, listOf(event) + alt).randomOrNull()
        val item = when {
            file != null -> Item(file, null, important)
            text != null -> Item(null, text, important)
            else -> return
        }
        if (interrupt) { stopVoice(); queue.clear() }
        else if (!important) queue.removeAll { !it.important }
        queue.addLast(item)
        while (queue.size > 4) queue.removeFirst()
        if (!busy) pump()
    }

    private fun pump() {
        if (busy) return
        val item = queue.removeFirstOrNull() ?: return
        busy = true
        startDuck()
        if (item.file != null) playFile(item.file) else speak(item.text ?: "")
    }

    private fun playFile(f: File) {
        val mp = MediaPlayer()
        voicePlayer = mp
        try {
            mp.setDataSource(f.absolutePath)
            mp.setVolume(voiceVolume, voiceVolume)
            mp.setOnPreparedListener { it.start() }
            mp.setOnCompletionListener { finish() }
            mp.setOnErrorListener { _, _, _ -> finish(); true }
            armTimeout(60_000)
            mp.prepareAsync()
        } catch (e: Exception) {
            finish()
        }
    }

    private fun speak(text: String) {
        val t = tts
        if (!ttsReady || t == null) { finish(); return }
        val id = "u${++uid}"
        currentUtterance = id
        armTimeout(8_000)
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, voiceVolume) }
        t.speak(text, TextToSpeech.QUEUE_FLUSH, params, id)
    }

    private fun finish() {
        cancelTimeout()
        voicePlayer?.let {
            try { it.setOnCompletionListener(null); it.setOnErrorListener(null); it.release() } catch (e: Exception) { }
        }
        voicePlayer = null
        currentUtterance = ""
        busy = false
        if (queue.isEmpty()) endDuck()
        pump()
    }

    private fun stopVoice() {
        cancelTimeout()
        voicePlayer?.let {
            try { it.setOnCompletionListener(null); it.setOnErrorListener(null); it.stop(); it.release() } catch (e: Exception) { }
        }
        voicePlayer = null
        currentUtterance = ""
        try { tts?.stop() } catch (e: Exception) { }
        busy = false
    }

    private fun armTimeout(ms: Long) {
        cancelTimeout()
        val r = Runnable { finish() }
        timeout = r
        handler.postDelayed(r, ms)
    }

    private fun cancelTimeout() {
        timeout?.let { handler.removeCallbacks(it) }
        timeout = null
    }

    private fun startDuck() { if (!ducked) { ducked = true; music.duckStart() } }
    private fun endDuck() { if (ducked) { ducked = false; music.duckEnd() } }

    // ------------------------------------------------------------------ fanfarria y efectos

    /** Fanfarria de celebración (suena a la vez que la voz). Sin archivo: jingle arcade por código. */
    fun fanfare() {
        val f = media.voiceFiles(pack, listOf("fanfarria")).randomOrNull()
        if (f == null) { jingle(); return }
        val mp = MediaPlayer()
        music.duckStart()
        try {
            mp.setDataSource(f.absolutePath)
            mp.setVolume(voiceVolume, voiceVolume)
            mp.setOnPreparedListener { it.start() }
            mp.setOnCompletionListener { it.release(); music.duckEnd() }
            mp.setOnErrorListener { m, _, _ -> m.release(); music.duckEnd(); true }
            mp.prepareAsync()
        } catch (e: Exception) {
            try { mp.release() } catch (e2: Exception) { }
            music.duckEnd()
        }
    }

    private fun jingle() {
        val seq = listOf(
            ToneGenerator.TONE_DTMF_3, ToneGenerator.TONE_DTMF_6,
            ToneGenerator.TONE_DTMF_9, ToneGenerator.TONE_DTMF_P
        )
        seq.forEachIndexed { i, t -> handler.postDelayed({ tone?.startTone(t, 90) }, i * 110L) }
    }

    /** Efecto instantáneo (SoundPool) desde Efectos/<nombre>.wav|mp3|ogg; opcionalmente un tono si no existe. */
    fun sfx(name: String, fallbackTone: Int? = null) {
        val id = effectIds[name.lowercase()]
        if (id != null) pool.play(id, voiceVolume, voiceVolume, 1, 0, 1f)
        else if (fallbackTone != null) tone?.startTone(fallbackTone, 80)
    }

    fun reloadEffects(files: Map<String, File>) {
        if (files == loadedEffects) return
        loadedEffects = files
        effectIds.values.forEach { pool.unload(it) }
        effectIds.clear()
        files.forEach { (name, f) ->
            try { effectIds[name] = pool.load(f.absolutePath, 1) } catch (e: Exception) { }
        }
    }

    fun release() {
        stopVoice()
        queue.clear()
        try { tts?.shutdown() } catch (e: Exception) { }
        try { pool.release() } catch (e: Exception) { }
        try { tone?.release() } catch (e: Exception) { }
    }
}
