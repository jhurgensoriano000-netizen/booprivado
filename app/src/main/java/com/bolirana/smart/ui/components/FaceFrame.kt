package com.bolirana.smart.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.bolirana.smart.Face
import com.bolirana.smart.FrameKind
import java.io.File

fun frameFile(frames: Map<String, File>, kind: FrameKind): File? = frames[
    when (kind) { FrameKind.RANA -> "rana"; FrameKind.BLANQ -> "blanqueada"; FrameKind.MONONA -> "monona" }
]

/**
 * Marco animado sobre la foto/avatar del jugador al hacer rana, moñona o blanquear.
 * Si existe Marcos/rana.png, blanqueada.png o monona.png (PNG con transparencia) se usa ese; si no, uno por código.
 */
@Composable
fun FaceFrame(kind: FrameKind, userFile: File?, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "ff")
    val pulse by inf.animateFloat(0.4f, 1f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "p")
    if (userFile != null && userFile.exists()) {
        AsyncImage(model = userFile, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier)
        return
    }
    val col = when (kind) {
        FrameKind.RANA -> Color(0xFF00E676)
        FrameKind.BLANQ -> Color(0xFFFF1744)
        FrameKind.MONONA -> Color(0xFFFFC107)
    }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.07f
            if (kind == FrameKind.BLANQ) {
                drawCircle(Color(0x44FF1744), size.minDimension / 2f)
                for (fx in listOf(0.3f, 0.64f)) {   // lágrimas
                    drawOval(Color(0xFF4FC3F7), Offset(size.width * fx, size.height * (0.5f + 0.1f * pulse)),
                        Size(size.width * 0.07f, size.height * 0.15f))
                }
            }
            drawCircle(col.copy(alpha = pulse), size.minDimension / 2f - stroke / 2f, style = Stroke(stroke))
        }
        when (kind) {
            FrameKind.RANA -> FrogArt(Modifier.align(Alignment.TopEnd).fillMaxSize(0.42f))
            FrameKind.MONONA -> CrownArt(Modifier.align(Alignment.TopCenter).fillMaxSize(0.5f))
            FrameKind.BLANQ -> {}
        }
    }
}

/** Cara del jugador con su marco (para el centro de la pantalla). */
@Composable
fun FramedFace(face: Face, kind: FrameKind, frames: Map<String, File>, modifier: Modifier = Modifier) {
    Box(modifier) {
        Box(Modifier.align(Alignment.Center).fillMaxSize(0.8f)) { PlayerAvatar(face.avatar, face.photo, Modifier.fillMaxSize()) }
        FaceFrame(kind, frameFile(frames, kind), Modifier.fillMaxSize())
    }
}
