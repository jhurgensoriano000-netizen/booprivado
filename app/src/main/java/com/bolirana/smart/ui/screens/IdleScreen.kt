package com.bolirana.smart.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bolirana.smart.MainViewModel
import com.bolirana.smart.ui.Pal
import com.bolirana.smart.ui.components.FrogArt
import com.bolirana.smart.ui.components.OutlinedText
import com.bolirana.smart.ui.components.PublicityCarousel

/** Espera: carrusel de publicidad del usuario o, si la carpeta está vacía, un cartel neón por código. */
@Composable
fun IdleScreen(vm: MainViewModel) {
    val idx by vm.media.index.collectAsState()
    val msg by vm.idleMessage.collectAsState()
    val line by vm.billingLine.collectAsState()
    val inf = rememberInfiniteTransition(label = "idle")
    val pulse by inf.animateFloat(0.45f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "p")

    Box(Modifier.fillMaxSize()) {
        if (idx.publicity.isNotEmpty()) {
            PublicityCarousel(idx.publicity, Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)))
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xBB000000)).padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("$msg   •   $line", color = Color.White.copy(alpha = pulse), fontSize = 34.sp, fontWeight = FontWeight.Black)
            }
        } else {
            NeonSign(pulse, msg, line)
        }
    }
}

@Composable
private fun NeonSign(pulse: Float, msg: String, line: String) {
    val inf = rememberInfiniteTransition(label = "neon")
    val hue by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "h")
    val bob by inf.animateFloat(-14f, 14f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        FrogArt(Modifier.size(180.dp).graphicsLayer { translationY = bob })
        OutlinedText("BOLIRANA SMART", Color.hsv(hue, 0.7f, 1f), Color.hsv((hue + 180f) % 360f, 1f, 0.45f), 68.sp)
        Spacer(Modifier.height(16.dp))
        Text(msg, color = Color.White.copy(alpha = pulse), fontSize = 40.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(line, color = Pal.Cyan, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}
