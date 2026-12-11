package com.bolirana.smart.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bolirana.smart.domain.Throw

/** Texto con contorno (puntajes verdes con borde negro, como en las fotos). */
@Composable
fun OutlinedText(
    text: String, color: Color, outline: Color, fontSize: TextUnit,
    modifier: Modifier = Modifier, fontWeight: FontWeight = FontWeight.Black
) {
    Box(modifier) {
        Text(
            text, color = outline, fontSize = fontSize, fontWeight = fontWeight, maxLines = 1, softWrap = false,
            style = TextStyle(drawStyle = Stroke(width = 9f, join = StrokeJoin.Round))
        )
        Text(text, color = color, fontSize = fontSize, fontWeight = fontWeight, maxLines = 1, softWrap = false)
    }
}

/** Punto discreto de estado USB: verde = Arduino conectado, rojo = desconectado. */
@Composable
fun UsbDot(connected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier.size(14.dp).clip(CircleShape)
            .background(if (connected) Color(0xFF00E676) else Color(0xFFFF1744))
            .border(1.dp, Color(0x88000000), CircleShape)
    )
}

/** Las 6 bolas del turno, mostrando cuánto marcó cada tiro. */
@Composable
fun BallIndicators(round: List<Throw>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for (i in 0 until 6) {
            val t = round.getOrNull(i)
            val bg = when {
                t == null -> Color(0x33FFFFFF)
                t.code == '0' -> Color(0xFFB71C1C)
                else -> Color(0xFF2E7D32)
            }
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(bg).border(2.dp, Color(0xAAFFFFFF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (t != null) Text(t.points.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1)
            }
        }
    }
}
