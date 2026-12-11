package com.bolirana.smart.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bolirana.smart.MainViewModel
import com.bolirana.smart.ui.Pal
import com.bolirana.smart.ui.configRows
import com.bolirana.smart.ui.components.FrogArt

@Composable
fun ConfigScreen(vm: MainViewModel) {
    val c by vm.config.collectAsState()
    val cursor by vm.cursor.collectAsState()
    val usb by vm.serial.connected.collectAsState()
    val media by vm.media.index.collectAsState()
    val billingLine by vm.billingLine.collectAsState()
    val admin by vm.admin.collectAsState()

    val rows = configRows(c, admin)

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(0.72f).fillMaxHeight().padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            rows.forEachIndexed { i, (label, value) ->
                ConfigRow(label, value, i == cursor, Modifier.weight(1f).fillMaxWidth())
            }
        }
        Column(Modifier.weight(0.28f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.fillMaxWidth().weight(0.9f).clip(RoundedCornerShape(6.dp))
                    .background(if (usb) Color(0xFF2ECC40) else Color(0xFFD32F2F)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (usb) "ARDUINO CONECTADO\nCUENTAN TODOS LOS SENSORES" else "ARDUINO DESCONECTADO\nREVISE EL CABLE USB",
                    color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center
                )
            }
            Box(Modifier.fillMaxWidth().weight(1.2f), contentAlignment = Alignment.Center) {
                FrogArt(Modifier.fillMaxSize(0.9f))
            }
            Text(billingLine, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
            Box(
                Modifier.fillMaxWidth().weight(0.7f).clip(RoundedCornerShape(6.dp)).background(Color(0xFFE53935)),
                contentAlignment = Alignment.Center
            ) { Text(admin.billingMode.label, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black) }
            Text(
                "N: bajar   E: cambiar\nE 2 s: cambio rápido\nN 3 s: volver\n" +
                    (if (media.usingFallback) "MEDIA (sin permiso total):\n" else "MEDIA:\n") + media.rootPath,
                color = Color(0xCCFFFFFF), fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ConfigRow(label: String, value: String, selected: Boolean, modifier: Modifier) {
    val bg = if (selected) Brush.horizontalGradient(listOf(Color(0xFFD32F2F), Color(0xFFFF5722)))
    else Brush.horizontalGradient(listOf(Color(0xFF0D47A1), Color(0xFF1565C0)))
    BoxWithConstraints(
        modifier.clip(RoundedCornerShape(4.dp)).background(bg)
            .border(2.dp, Color(0xAAFFFFFF), RoundedCornerShape(4.dp))
    ) {
        val fs = (maxHeight.value * 0.5f).sp
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (value.isEmpty()) "$label...." else "$label...", color = Color.White, fontSize = fs, fontWeight = FontWeight.Black, maxLines = 1)
            Spacer(Modifier.width(12.dp))
            Text(value, color = if (selected) Pal.Gold else Pal.Cyan, fontSize = fs, fontWeight = FontWeight.Black, maxLines = 1)
        }
    }
}
