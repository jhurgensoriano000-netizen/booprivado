package com.bolirana.smart.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.fillMaxSize
import coil.compose.AsyncImage
import com.bolirana.smart.ui.playerColor
import java.io.File

/** 8 avatares dibujados por código: la misma rana con distinto color y accesorio. */
@Composable
fun AvatarArt(id: Int, modifier: Modifier = Modifier) {
    val k = ((id % 8) + 8) % 8
    Box(modifier) {
        FrogArt(Modifier.fillMaxSize(), playerColor(k))
        Canvas(Modifier.fillMaxSize()) { accessory(k) }
    }
}

private fun DrawScope.accessory(k: Int) {
    val w = size.width
    val h = size.height
    when (k) {
        1 -> { // sombrero
            drawOval(Color(0xFF6D4C41), Offset(w * 0.08f, h * 0.12f), Size(w * 0.84f, h * 0.14f))
            drawRoundRect(Color(0xFF8D6E63), Offset(w * 0.28f, h * 0.0f), Size(w * 0.44f, h * 0.18f), CornerRadius(w * 0.05f))
            drawRect(Color(0xFFFFC107), Offset(w * 0.28f, h * 0.11f), Size(w * 0.44f, h * 0.04f))
        }
        2 -> { // gafas
            drawCircle(Color.Black, w * 0.12f, Offset(w * 0.28f, h * 0.3f), style = Stroke(w * 0.03f))
            drawCircle(Color.Black, w * 0.12f, Offset(w * 0.72f, h * 0.3f), style = Stroke(w * 0.03f))
            drawLine(Color.Black, Offset(w * 0.4f, h * 0.3f), Offset(w * 0.6f, h * 0.3f), w * 0.03f)
        }
        3 -> { // corona
            val p = Path().apply {
                moveTo(w * 0.3f, h * 0.16f); lineTo(w * 0.3f, h * 0.02f); lineTo(w * 0.4f, h * 0.1f)
                lineTo(w * 0.5f, h * 0.0f); lineTo(w * 0.6f, h * 0.1f); lineTo(w * 0.7f, h * 0.02f)
                lineTo(w * 0.7f, h * 0.16f); close()
            }
            drawPath(p, Color(0xFFFFC107))
        }
        4 -> { // bigote
            drawArc(Color(0xFF3E2723), 200f, 140f, false, Offset(w * 0.3f, h * 0.5f), Size(w * 0.4f, h * 0.14f),
                style = Stroke(w * 0.045f, cap = StrokeCap.Round))
        }
        5 -> { // gorra
            drawArc(Color(0xFF1565C0), 180f, 180f, true, Offset(w * 0.2f, h * 0.0f), Size(w * 0.6f, h * 0.3f))
            drawRoundRect(Color(0xFF0D47A1), Offset(w * 0.5f, h * 0.13f), Size(w * 0.42f, h * 0.05f), CornerRadius(w * 0.02f))
        }
        6 -> { // cinta
            drawRect(Color(0xFFE53935), Offset(w * 0.14f, h * 0.14f), Size(w * 0.72f, h * 0.06f))
        }
        7 -> { // corbatín
            val p = Path().apply {
                moveTo(w * 0.5f, h * 0.84f); lineTo(w * 0.34f, h * 0.76f); lineTo(w * 0.34f, h * 0.92f); close()
                moveTo(w * 0.5f, h * 0.84f); lineTo(w * 0.66f, h * 0.76f); lineTo(w * 0.66f, h * 0.92f); close()
            }
            drawPath(p, Color(0xFFD50000))
        }
        else -> {}
    }
}

/** Foto de la webcam (recortada en círculo) o, si no hay, el avatar de código. */
@Composable
fun PlayerAvatar(avatar: Int, photo: File?, modifier: Modifier = Modifier) {
    if (photo != null && photo.exists()) {
        AsyncImage(
            model = photo, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = modifier.clip(CircleShape)
        )
    } else {
        AvatarArt(avatar, modifier)
    }
}
