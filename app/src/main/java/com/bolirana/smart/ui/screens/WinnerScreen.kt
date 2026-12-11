package com.bolirana.smart.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bolirana.smart.MainViewModel
import com.bolirana.smart.ui.Pal
import com.bolirana.smart.ui.displayName
import com.bolirana.smart.data.GameMode
import com.bolirana.smart.ui.components.BottleArt
import com.bolirana.smart.ui.components.Confetti
import com.bolirana.smart.ui.components.CrownArt
import com.bolirana.smart.ui.components.OutlinedText
import com.bolirana.smart.ui.components.UserAnimation

@Composable
fun WinnerScreen(vm: MainViewModel) {
    val st by vm.engine.state.collectAsState()
    val s = st ?: return
    val inf = rememberInfiniteTransition(label = "win")
    val bob by inf.animateFloat(-10f, 10f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
    val beer by vm.beerWon.collectAsState()
    val names by vm.gameNames.collectAsState()
    val tour by vm.isTournament.collectAsState()
    val beerAnim = remember { vm.media.pickAnimation("premio_cerveza") }
    val anim = remember { vm.media.pickAnimation("ganador") }
    val top = s.players.sortedByDescending { it.score }.take(if (beer) 3 else 5)

    Box(Modifier.fillMaxSize()) {
        Confetti(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
            if (anim != null) UserAnimation(anim, Modifier.size(200.dp))
            else CrownArt(Modifier.size(150.dp).graphicsLayer { translationY = bob })
            OutlinedText(if (tour) "¡CAMPEÓN!" else if (s.wonByMonona) "¡MOÑONA!" else "¡GANADOR!", Pal.Gold, Color(0xFFB71C1C), 72.sp)
            val winNames = s.winners.joinToString("  y  ") { displayName(names, it) }
            OutlinedText(winNames, Color.White, Color.Black, 48.sp)
            val members = s.winners.map { vm.memberNames(it) }.filter { it.isNotEmpty() }.joinToString("   |   ")
            if (members.isNotEmpty()) Text(members, color = Pal.Cyan, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (s.winners.size > 1) {
                Text("¡Eran pareja! (Gallo Tapao)", color = Pal.Cyan, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            if (beer) {
                Spacer(Modifier.height(6.dp))
                if (beerAnim != null) UserAnimation(beerAnim, Modifier.size(110.dp)) else BottleArt(Modifier.size(80.dp))
                OutlinedText("¡PREMIO: UNA CERVEZA!", Pal.Neon, Color.Black, 38.sp)
            }
            Spacer(Modifier.height(14.dp))
            top.forEach { p ->
                Text(
                    "${displayName(names, p.id)}   ${p.score} ${when (s.config.mode) { GameMode.GUERRA -> "vidas"; GameMode.ESCALERA -> "pasos"; else -> "pts" }}" + if (p.id in s.winners) "   ★" else "",
                    color = if (p.id in s.winners) Pal.Gold else Color(0xCCFFFFFF),
                    fontSize = 22.sp, fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(14.dp))
            Text("E: nueva partida   |   N: inicio   |   N 3 s: deshacer último tiro",
                color = Color(0xCCFFFFFF), fontSize = 18.sp)
        }
    }
}
