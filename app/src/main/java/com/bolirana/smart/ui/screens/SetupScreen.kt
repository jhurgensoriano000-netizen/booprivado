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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.bolirana.smart.MainViewModel
import com.bolirana.smart.SetupStage
import com.bolirana.smart.ui.Pal
import com.bolirana.smart.ui.components.AvatarArt
import com.bolirana.smart.ui.components.OutlinedText
import com.bolirana.smart.ui.components.WebcamPreview

@Composable
fun SetupScreen(vm: MainViewModel) {
    val st by vm.setupState.collectAsState()
    val admin by vm.admin.collectAsState()
    val s = st ?: return
    val names by vm.allNames.collectAsState()

    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        OutlinedText("JUGADOR ${s.index + 1} DE ${s.total}", Pal.Gold, Color.Black, 36.sp)
        Spacer(Modifier.height(8.dp))

        if (s.stage == SetupStage.AVATAR) {
            Text("ELIJA SU AVATAR", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            val tiles = if (admin.webcam) 9 else 8
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in 0 until tiles) {
                    val sel = i == s.avatar
                    Box(
                        Modifier.size(if (sel) 100.dp else 72.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (sel) Color(0xFFD32F2F) else Color(0xAA0D47A1))
                            .border(if (sel) 4.dp else 1.dp, if (sel) Color.White else Color(0x66FFFFFF), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (i == 8) Text("FOTO", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        else AvatarArt(i, Modifier.fillMaxSize(0.85f))
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("N: siguiente    E: aceptar    E 2 s: los demás por defecto y empezar    N 3 s: atrás",
                color = Color(0xCCFFFFFF), fontSize = 18.sp, textAlign = TextAlign.Center)
        } else {
            Text("FOTO CON WEBCAM", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.size(320.dp, 240.dp).clip(RoundedCornerShape(12.dp)).border(4.dp, Color.White, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                WebcamPreview(vm, Modifier.fillMaxSize())
                if (s.photo != null) {
                    AsyncImage(model = s.photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                if (s.countdown > 0) {
                    OutlinedText(s.countdown.toString(), Pal.Gold, Color.Black, 120.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (s.message.isNotEmpty()) Text(s.message, color = Color(0xFFFF5252), fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(
                if (s.photo != null) "E: aceptar foto    N: repetir"
                else "E: tomar foto (cuenta 3-2-1)    N: volver",
                color = Color(0xCCFFFFFF), fontSize = 18.sp
            )
        }
        Text(names.getOrNull(s.index) ?: "", color = Pal.Cyan, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}
