package com.bolirana.smart.ui.components

import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.bolirana.smart.media.isGif
import com.bolirana.smart.media.isLottie
import com.bolirana.smart.media.isVideo
import com.bolirana.smart.util.Constants
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun rememberGifLoader(): ImageLoader {
    val ctx = LocalContext.current
    return remember {
        ImageLoader.Builder(ctx).components {
            if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
        }.build()
    }
}

/** Reproductor ExoPlayer (lista de archivos). */
@OptIn(UnstableApi::class)
@Composable
fun VideoView(
    files: List<File>,
    modifier: Modifier = Modifier,
    mute: Boolean = true,
    repeat: Boolean = true,
    zoom: Boolean = true,
    onEnded: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val endedCb by rememberUpdatedState(onEnded)
    val player = remember(files, mute, repeat) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItems(files.map { MediaItem.fromUri(Uri.fromFile(it)) })
            repeatMode = if (repeat) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
            volume = if (mute) 0f else 1f
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) endedCb() }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    AndroidView(
        factory = { c ->
            PlayerView(c).apply {
                useController = false
                resizeMode = if (zoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                this.player = player
            }
        },
        update = { it.player = player },
        modifier = modifier
    )
}

@Composable
private fun KenBurns(file: File, loader: ImageLoader, modifier: Modifier) {
    val inf = rememberInfiniteTransition(label = "kb")
    val s by inf.animateFloat(1.05f, 1.22f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "s")
    val x by inf.animateFloat(-0.04f, 0.04f, infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Reverse), label = "x")
    AsyncImage(
        model = file, contentDescription = null, imageLoader = loader,
        modifier = modifier.graphicsLayer { scaleX = s; scaleY = s; translationX = x * size.width },
        contentScale = ContentScale.Crop
    )
}

@Composable
private fun Slideshow(files: List<File>, modifier: Modifier) {
    val loader = rememberGifLoader()
    var idx by remember(files) { mutableIntStateOf(0) }
    LaunchedEffect(files) {
        if (files.size > 1) while (true) {
            delay(if (files[idx.coerceIn(0, files.lastIndex)].isGif()) 15000L else 12000L)
            idx = (idx + 1) % files.size
        }
    }
    Crossfade(targetState = idx.coerceIn(0, files.lastIndex), modifier = modifier, animationSpec = tween(1500), label = "bg") { i ->
        val f = files[i]
        if (f.isGif()) AsyncImage(f, null, loader, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else KenBurns(f, loader, Modifier.fillMaxSize())
    }
}

/** Fondo: video mp4 en bucle > GIF/imágenes con Ken Burns > fondo espacial por código. */
@Composable
fun MediaBackground(files: List<File>, modifier: Modifier = Modifier) {
    val videos = files.filter { it.isVideo() }
    val stills = files.filter { !it.isVideo() }
    Box(modifier) {
        when {
            videos.isNotEmpty() -> VideoView(videos, Modifier.fillMaxSize(), mute = true, repeat = true, zoom = true)
            stills.isNotEmpty() -> Slideshow(stills, Modifier.fillMaxSize())
            else -> SpaceBackground(Modifier.fillMaxSize())
        }
        if (files.isNotEmpty()) Box(Modifier.fillMaxSize().background(Color(0xAA000000)))  // capa oscura
    }
}

/** Carrusel de publicidad (imágenes, GIF y videos). */
@Composable
fun PublicityCarousel(files: List<File>, modifier: Modifier = Modifier) {
    val loader = rememberGifLoader()
    var idx by remember(files) { mutableIntStateOf(0) }
    val i = idx.coerceIn(0, files.lastIndex)
    val cur = files[i]
    LaunchedEffect(files, i) {
        if (!cur.isVideo() && files.size > 1) {
            delay(8000)
            idx = (i + 1) % files.size
        }
    }
    Crossfade(targetState = i, modifier = modifier.background(Color.Black), animationSpec = tween(800), label = "pub") { k ->
        val f = files[k]
        if (f.isVideo()) {
            VideoView(
                listOf(f), Modifier.fillMaxSize(), mute = !Constants.PUBLICITY_VIDEO_AUDIO,
                repeat = files.size == 1, zoom = false, onEnded = { idx = (k + 1) % files.size }
            )
        } else {
            AsyncImage(f, null, loader, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    }
}

/** Animación del usuario por evento: GIF, Lottie (.json), video corto o imagen. */
@Composable
fun UserAnimation(file: File, modifier: Modifier = Modifier) {
    val loader = rememberGifLoader()
    when {
        file.isVideo() -> VideoView(listOf(file), modifier, mute = !Constants.ANIMATION_VIDEO_AUDIO, repeat = true, zoom = false)
        file.isLottie() -> {
            val json = remember(file) { runCatching { file.readText() }.getOrDefault("") }
            val comp by rememberLottieComposition(LottieCompositionSpec.JsonString(json))
            LottieAnimation(comp, modifier, iterations = LottieConstants.IterateForever)
        }
        else -> AsyncImage(file, null, loader, modifier, contentScale = ContentScale.Fit)
    }
}
