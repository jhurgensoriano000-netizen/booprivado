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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bolirana.smart.MainViewModel
import com.bolirana.smart.domain.Bracket
import com.bolirana.smart.domain.Match
import com.bolirana.smart.ui.Pal
import com.bolirana.smart.ui.components.OutlinedText
import com.bolirana.smart.ui.displayName

@Composable
fun BracketScreen(vm: MainViewModel) {
    val b by vm.bracket.collectAsState()
    val names by vm.allNames.collectAsState()
    val msg by vm.bracketMessage.collectAsState()
    val br = b ?: return
    val cur = br.current()

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedText("CAMPEONATO", Pal.Gold, Color.Black, 34.sp)
            Spacer(Modifier.width(16.dp))
            if (msg.isNotEmpty()) Text(msg, color = Pal.Neon, fontSize = 26.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            br.rounds.forEachIndexed { ri, round ->
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceAround) {
                    Text(
                        Bracket.roundName(round.size), color = Pal.Cyan, fontSize = 16.sp, fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                    )
                    round.forEachIndexed { mi, m ->
                        MatchBox(m, names, isCurrent = cur == ri to mi, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            if (cur != null) "E: iniciar el siguiente duelo    N 3 s: salir del torneo"
            else "N 3 s: salir",
            color = Color(0xCCFFFFFF), fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun MatchBox(m: Match, names: List<String>, isCurrent: Boolean, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xCC0D1B6B))
            .border(if (isCurrent) 4.dp else 1.dp, if (isCurrent) Color(0xFFFF5252) else Color(0x88FFFFFF), RoundedCornerShape(6.dp))
    ) {
        for (side in 0..1) {
            val id = if (side == 0) m.a else m.b
            val won = id != null && m.winner == id
            Text(
                if (id == null) "—" else displayName(names, id).take(12),
                color = when { won -> Pal.Neon; m.winner != null && id != null -> Color(0x88FFFFFF); else -> Color.White },
                fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
