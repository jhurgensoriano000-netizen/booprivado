package com.bolirana.smart.media

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

object MediaExt {
    val VIDEO = setOf("mp4", "webm", "mkv", "mov", "3gp")
    val GIF = setOf("gif")
    val IMAGE = setOf("jpg", "jpeg", "png", "webp")
    val AUDIO = setOf("mp3", "ogg", "wav", "m4a", "aac")
    val LOTTIE = setOf("json")
}

fun File.isVideo() = extension.lowercase() in MediaExt.VIDEO
fun File.isGif() = extension.lowercase() in MediaExt.GIF
fun File.isImage() = extension.lowercase() in MediaExt.IMAGE
fun File.isLottie() = extension.lowercase() in MediaExt.LOTTIE

data class MediaIndex(
    val rootPath: String = "",
    val usingFallback: Boolean = true,            // true = sin permiso de "todos los archivos"
    val backgrounds: List<File> = emptyList(),
    val publicity: List<File> = emptyList(),
    val music: List<File> = emptyList(),
    val animations: Map<String, List<File>> = emptyMap(),
    val voices: Map<String, List<File>> = emptyMap(),   // clave = paquete en MAYÚSCULAS
    val effects: Map<String, File> = emptyMap(),         // clave = nombre sin extensión, minúsculas
    val frames: Map<String, File> = emptyMap()           // Marcos/: rana, blanqueada, monona (PNG con transparencia)
)

/**
 * Lee /BoliranaMedia/ (o la carpeta propia de la app si no hay permiso) y crea la estructura de carpetas.
 *   Fondos/  Publicidad/  Musica/  Efectos/  Voces/<Paquete>/  Animaciones/<evento>/
 */
class MediaAssetManager(private val ctx: Context, private val scope: CoroutineScope) {

    companion object {
        val ANIM_FOLDERS = listOf(
            "rana_grande", "rana_pequena", "botella", "ruleta", "puntaje_alto",
            "monona", "blanqueada", "cambio_turno", "ganador", "premio_cerveza"
        )
    }

    private val _index = MutableStateFlow(MediaIndex())
    val index: StateFlow<MediaIndex> = _index.asStateFlow()

    /** Vuelve a escanear las carpetas (al abrir la app, al volver a ella y al abrir la configuración). */
    fun rescan() {
        scope.launch(Dispatchers.IO) {
            val r = try { scanNow() } catch (e: Exception) { null }
            if (r != null) _index.value = r
        }
    }

    fun pickAnimation(folder: String): File? = _index.value.animations[folder]?.randomOrNull()

    fun voicePacks(): List<String> = _index.value.voices.keys.sorted().ifEmpty { listOf("NORMAL") }

    /** Archivos del paquete cuyo nombre sea el evento, o evento_2, evento2, evento_cool... (varios = aleatorio). */
    fun voiceFiles(pack: String, names: List<String>): List<File> {
        val list = _index.value.voices[pack.uppercase()] ?: return emptyList()
        val patterns = names.map { Regex("^" + Regex.escape(it.lowercase()) + "(_[a-z0-9_]+|\\d+)?$") }
        return list.filter { f ->
            val b = f.nameWithoutExtension.lowercase()
            patterns.any { it.matches(b) }
        }
    }

    private fun hasFullAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else ctx.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun resolveRoot(): Pair<File, Boolean> {
        if (hasFullAccess()) {
            val shared = File(Environment.getExternalStorageDirectory(), "BoliranaMedia")
            if (shared.exists() || shared.mkdirs()) return shared to false
        }
        val own = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "BoliranaMedia")
        own.mkdirs()
        return own to true
    }

    private fun scanNow(): MediaIndex {
        val (root, fallback) = resolveRoot()
        fun dir(vararg p: String): File = File(root, p.joinToString("/")).also { it.mkdirs() }
        fun list(d: File, exts: Set<String>): List<File> =
            d.listFiles()?.filter { it.isFile && !it.name.startsWith(".") && it.extension.lowercase() in exts }
                ?.sortedBy { it.name.lowercase() } ?: emptyList()

        val visual = MediaExt.VIDEO + MediaExt.GIF + MediaExt.IMAGE
        val bg = list(dir("Fondos"), visual)
        val pub = list(dir("Publicidad"), MediaExt.VIDEO + MediaExt.IMAGE + MediaExt.GIF)
        val music = list(dir("Musica"), MediaExt.AUDIO)
        val anims = ANIM_FOLDERS.associateWith { list(dir("Animaciones", it), visual + MediaExt.LOTTIE) }
        dir("Voces", "Normal")
        val voices = File(root, "Voces").listFiles()?.filter { it.isDirectory }
            ?.sortedBy { it.name.lowercase() }
            ?.associate { it.name.uppercase() to list(it, MediaExt.AUDIO) } ?: emptyMap()
        val effects = list(dir("Efectos"), MediaExt.AUDIO).associateBy { it.nameWithoutExtension.lowercase() }

        val frames = list(dir("Marcos"), MediaExt.IMAGE + MediaExt.GIF).associateBy { it.nameWithoutExtension.lowercase() }

        return MediaIndex(root.absolutePath, fallback, bg, pub, music, anims, voices, effects, frames)
    }
}
