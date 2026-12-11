package com.bolirana.smart.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bolirana.smart.MainViewModel
import com.bolirana.smart.PinPurpose
import com.bolirana.smart.ui.Pal
import com.bolirana.smart.ui.components.OutlinedText
import com.bolirana.smart.util.Constants

private val PANEL = Color(0xCC000A33)

// ------------------------------------------------------------------ PIN

@Composable
fun PinScreen(vm: MainViewModel) {
    val st by vm.pinState.collectAsState()
    val p = st ?: return
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        OutlinedText("ADMINISTRADOR", Pal.Gold, Color.Black, 44.sp)
        Spacer(Modifier.height(10.dp))
        Text(
            p.message, fontSize = 30.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            color = if (p.message.startsWith("PIN INC")) Color(0xFFFF5252) else Color.White
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            for (i in 0 until 4) {
                val entered = i < p.digits.size
                val active = i == p.digits.size
                Box(
                    Modifier.size(96.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (active) Color(0xFFD32F2F) else Color(0xFF0D47A1))
                        .border(3.dp, if (active) Color.White else Color(0x88FFFFFF), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        when { entered -> "●"; active -> p.current.toString(); else -> "" },
                        color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Black
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("N: cambiar número    E: aceptar número    N 3 s: cancelar", color = Color(0xCCFFFFFF), fontSize = 20.sp)
        if (p.purpose == PinPurpose.ENTER) Text("(3 intentos)", color = Color(0x99FFFFFF), fontSize = 16.sp)
    }
}

// ------------------------------------------------------------------ Menú

@Composable
fun AdminScreen(vm: MainViewModel) {
    val lines by vm.adminLines.collectAsState()
    val cursor by vm.adminCursor.collectAsState()
    val state = rememberLazyListState()
    LaunchedEffect(cursor) { state.animateScrollToItem((cursor - 3).coerceAtLeast(0)) }

    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(PANEL).padding(10.dp)) {
        OutlinedText("MENÚ DE ADMINISTRADOR", Pal.Gold, Color.Black, 30.sp)
        Spacer(Modifier.height(6.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = state, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            itemsIndexed(lines) { i, l ->
                val sel = i == cursor
                val bg = if (sel) Brush.horizontalGradient(listOf(Pal.RedA, Pal.RedB))
                else Brush.horizontalGradient(listOf(Color(0xFF0D47A1), Color(0xFF1565C0)))
                Row(
                    Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(4.dp)).background(bg)
                        .border(1.dp, Color(0x88FFFFFF), RoundedCornerShape(4.dp)).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(l.label, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 1, modifier = Modifier.weight(1f))
                    Text(l.value, color = if (sel) Pal.Gold else Pal.Cyan, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "N: bajar    E: cambiar / entrar    E 2 s: cambio grande o anterior    N 3 s: salir",
            color = Color(0xCCFFFFFF), fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
    }
}

// ------------------------------------------------------------------ Monitor serial

private fun holeLabel(c: Char): String = when (c) {
    'R' -> "RANA G."; 'r' -> "RANAS P."; 'B' -> "BOTELLA"; 'U' -> "RULETA"
    'M' -> "MONEDA"; '0' -> "BLANCO"; 'N' -> "BTN N"; 'E' -> "BTN E"
    else -> "HUECO ${Constants.HOLE_CODES.indexOf(c) + 1}"
}

@Composable
private fun MonBox(code: Char, count: Int, lit: Boolean, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(8.dp))
            .background(if (lit) Color(0xFF2ECC40) else Color(0xFF0D47A1))
            .border(2.dp, if (lit) Color.White else Color(0x88FFFFFF), RoundedCornerShape(8.dp)),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text(code.toString(), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
        Text(holeLabel(code), color = Color(0xFFE3F2FD), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text("x$count", color = Pal.Gold, fontSize = 14.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
fun MonitorScreen(vm: MainViewModel) {
    val log by vm.monitorLog.collectAsState()
    val litSet by vm.monitorLit.collectAsState()
    val counts by vm.monitorCounts.collectAsState()
    val ledTxt by vm.monitorLed.collectAsState()
    val usb by vm.serial.connected.collectAsState()
    val holes = Constants.HOLE_CODES.toList()

    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(PANEL).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedText("MONITOR SERIAL / TEST DE HUECOS", Pal.Gold, Color.Black, 26.sp)
            Spacer(Modifier.weight(1f))
            Text(
                if (usb) "ARDUINO CONECTADO" else "ARDUINO DESCONECTADO",
                color = if (usb) Color(0xFF00E676) else Color(0xFFFF5252), fontSize = 18.sp, fontWeight = FontWeight.Black
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(0.62f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                holes.chunked(7).forEach { rowCodes ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowCodes.forEach { c -> MonBox(c, counts[c] ?: 0, c in litSet, Modifier.weight(1f).fillMaxHeight()) }
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf('0', 'M', 'N', 'E').forEach { c -> MonBox(c, counts[c] ?: 0, c in litSet, Modifier.weight(1f).fillMaxHeight()) }
                }
            }
            Column(
                Modifier.weight(0.38f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(Color(0xAA000000)).padding(8.dp)
            ) {
                Text("ÚLTIMAS TRAMAS", color = Pal.Cyan, fontSize = 14.sp, fontWeight = FontWeight.Black)
                log.forEach {
                    Text(it, color = Color.White, fontSize = 13.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "$ledTxt      E: siguiente efecto de luces      N 3 s: volver",
            color = Color(0xCCFFFFFF), fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
    }
}

// ------------------------------------------------------------------ Editor de texto

@Composable
fun TextEditScreen(vm: MainViewModel) {
    val st by vm.textEdit.collectAsState()
    val tokens = vm.editTokens()
    val inf = rememberInfiniteTransition(label = "cur")
    val blink by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "b")

    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        OutlinedText(st.title, Pal.Gold, Color.Black, 32.sp)
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xCC000000))
                .border(2.dp, Color.White, RoundedCornerShape(8.dp)).padding(12.dp)
        ) {
            Text(st.text + if (blink > 0.5f) "_" else " ", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            for (off in -2..2) {
                val t = tokens[(st.charIdx + off + tokens.size * 2) % tokens.size]
                val cur = off == 0
                Box(
                    Modifier.size(if (cur) 110.dp else 70.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (cur) Color(0xFFD32F2F) else Color(0xFF0D47A1))
                        .border(2.dp, if (cur) Color.White else Color(0x66FFFFFF), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (t == " ") "ESP" else t, color = Color.White, textAlign = TextAlign.Center,
                        fontSize = if (t.length > 1) (if (cur) 18.sp else 12.sp) else (if (cur) 52.sp else 30.sp),
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("N: siguiente letra    E: elegir    <LISTO> o E 2 s: guardar    N 3 s: cancelar", color = Color(0xCCFFFFFF), fontSize = 18.sp)
    }
}

// ------------------------------------------------------------------ Avisos de tiempo

@Composable
fun TimeWarningBanner(line: String, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "warn")
    val a by inf.animateFloat(0.35f, 1f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "a")
    Box(
        modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFD50000).copy(alpha = a)).padding(horizontal = 22.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("¡SE ACABA EL TIEMPO!  $line", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
fun TimeExpiredOverlay() {
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            OutlinedText("¡TIEMPO AGOTADO!", Color(0xFFFF5252), Color.Black, 64.sp)
            Spacer(Modifier.height(10.dp))
            Text("INSERTE MONEDA PARA CONTINUAR", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Text("(la partida queda guardada)", color = Pal.Cyan, fontSize = 20.sp)
        }
    }
}
