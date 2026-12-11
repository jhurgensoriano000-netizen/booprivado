package com.bolirana.smart.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bolirana.smart.Face
import com.bolirana.smart.FxKind
import com.bolirana.smart.PlayerFx
import com.bolirana.smart.MainViewModel
import com.bolirana.smart.UiFx
import com.bolirana.smart.data.GameMode
import com.bolirana.smart.data.TurnMode
import com.bolirana.smart.domain.Bowling
import com.bolirana.smart.domain.ModeRules
import com.bolirana.smart.ui.displayName
import com.bolirana.smart.util.Constants
import com.bolirana.smart.domain.GameState
import com.bolirana.smart.domain.Phase
import com.bolirana.smart.ui.Pal
import com.bolirana.smart.ui.components.*
import com.bolirana.smart.ui.playerColor
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class RowCtx(val names: List<String>, val face: (Int) -> Face, val pfx: PlayerFx?, val frames: Map<String, File>)

@Composable
fun GameScreen(vm: MainViewModel) {
    val st by vm.engine.state.collectAsState()
    val fx by vm.overlay.collectAsState()
    val lit by vm.lit.collectAsState()
    val admin by vm.admin.collectAsState()
    val billingLine by vm.billingLine.collectAsState()
    val warn by vm.timeWarning.collectAsState()
    val expired by vm.timeExpired.collectAsState()
    val names by vm.gameNames.collectAsState()
    val avatars by vm.gameAvatars.collectAsState()
    val photos by vm.gamePhotos.collectAsState()
    val s = st ?: return
    val pfx by vm.playerFx.collectAsState()
    val mediaIdx by vm.media.index.collectAsState()
    val faceOf: (Int) -> Face = { i -> vm.faceOf(i, s.turns.getOrElse(i) { 0 }) }
    val rowCtx = RowCtx(names, faceOf, pfx, mediaIdx.frames)
    val cols = if (s.players.size <= 6) 1 else 2

    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(if (cols == 1) 0.37f else 0.47f).fillMaxHeight()) { PlayerList(s, cols, rowCtx) }
            Box(Modifier.weight(if (cols == 1) 0.29f else 0.19f).fillMaxHeight()) { CenterZone(fx, mediaIdx.frames) }
            Box(Modifier.weight(0.34f).fillMaxHeight()) {
                Column(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(Pal.Panel).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(54.dp)) {
                            val af = faceOf(s.current)
                            PlayerAvatar(af.avatar, af.photo, Modifier.fillMaxSize())
                            val pf = pfx
                            if (pf != null && pf.player == s.current) FaceFrame(pf.kind, frameFile(mediaIdx.frames, pf.kind), Modifier.fillMaxSize())
                        }
                        Column {
                            Text("${if (s.config.teamSize > 1) faceOf(s.current).name else displayName(names, s.current)} ACTIVADO", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black, maxLines = 1)
                            Spacer(Modifier.height(4.dp))
                            BallIndicators(s.round)
                        }
                    }
                    LedDigits(s.turnPoints.toString().padStart(4, '0'), Modifier.fillMaxWidth().height(84.dp))
                    BoardView(admin, lit, Modifier.weight(1f).fillMaxWidth(), s.target)
                    Rules(s, billingLine)
                }
            }
        }
        if (expired) TimeExpiredOverlay()
        else if (warn) TimeWarningBanner(billingLine, Modifier.align(Alignment.TopCenter))
        if (s.phase == Phase.TURN_CHANGE) {
            val turnAnim = remember(s.current) { vm.media.pickAnimation("cambio_turno") }
            TurnChangeOverlay(s.current, turnAnim, if (s.config.teamSize > 1) "${faceOf(s.current).name} (${displayName(names, s.current)})" else displayName(names, s.current))
        }
    }
}

private fun targetLabel(c: Char): String = when (c) {
    'R' -> "RANA GRANDE"
    'B' -> "BOTELLA"
    else -> "HUECO ${Constants.SCORE_HOLES.indexOf(c) + 5} ($c)"
}

@Composable
private fun Rules(s: GameState, billingLine: String) {
    val c = s.config
    val m = c.mode
    val who = if (c.teamSize > 1) "Equipos de ${c.teamSize}" else "Jugadores"
    val l1 = when (m) {
        GameMode.GUERRA -> "${c.players} ${who} · ${c.target} vidas"
        GameMode.BOLIBOLOS -> "${c.players} ${who} · 10 entradas"
        GameMode.ESCALERA -> "${c.players} ${who} · ${s.ladder.size} escalones"
        else -> "${c.players} ${who}"
    }
    val l2 = when (m) {
        GameMode.CLASICA -> "Chico a ${c.target} Puntos"
        GameMode.RANASOS -> "Ranasos a ${c.target} Puntos"
        GameMode.CAMPEONATO -> "Duelo a ${c.target} Puntos"
        GameMode.VEINTIUNO -> "21: exacto a ${c.target}"
        GameMode.BOLITEJO -> "Bolitejo a ${c.target}"
        GameMode.BOLIBOLOS -> {
            val b = s.bowl.getOrNull(s.current)
            val inf = Bowling.info(b?.rolls ?: emptyList())
            "Entrada ${inf.frame}/10 · Intento ${if (inf.first) 1 else 2}"
        }
        GameMode.GUERRA -> "Gana el último en pie"
        GameMode.ESCALERA -> "Objetivo: ${s.target?.let { targetLabel(it) } ?: "-"}  (${s.aux.getOrNull(s.current) ?: 0}/${s.ladder.size})"
    }
    val l3 = when (m) {
        GameMode.CLASICA -> "INDIVIDUALES  ${if (c.galloTapado) "CON GALLO TAPAO" else "SIN GALLO TAPAO"}"
        else -> "MODO ${m.label}"
    }
    val l4 = when {
        ModeRules.usesMonona(m) -> "${if (c.monona) "Con Moñona" else "Sin Moñona"} · ${if (c.turnMode == TurnMode.SEGUIDOS) "Seguidos" else "Intercalados"}"
        ModeRules.usesTurn(m) -> if (c.turnMode == TurnMode.SEGUIDOS) "Seguidos" else "Intercalados"
        else -> "6 bolas seguidas"
    }
    Column {
        Text(l1, color = Pal.Cyan, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(l2, color = Pal.Neon, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(l3, color = Pal.Gold, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1)
        Text(l4, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(billingLine, color = Pal.Gold, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Text("Balines: ${s.balines}   Malas: ${s.malas}", color = Color(0xCCFFFFFF), fontSize = 14.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
    }
}

// ------------------------------------------------------------------ lista de jugadores

@Composable
private fun PlayerList(s: GameState, cols: Int, ctx: RowCtx) {
    val n = s.players.size
    if (cols == 1) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val rowH = (maxHeight / n.coerceAtLeast(1)).coerceAtMost(150.dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 0 until n) PlayerRow(i, s, ctx, Modifier.fillMaxWidth().height(rowH - 4.dp))
            }
        }
        return
    }
    // 7..48 jugadores: 2 columnas x 6 filas por página; rota las páginas automáticamente
    val perPage = 12
    val pages = (n + perPage - 1) / perPage
    val activePage = s.current / perPage
    var page by remember { mutableIntStateOf(activePage) }
    LaunchedEffect(s.current) { page = activePage }
    LaunchedEffect(pages, s.current) {
        if (pages > 1) while (true) {
            delay(if (page == activePage) 6000L else 3000L)
            page = (page + 1) % pages
        }
    }
    val from = page.coerceIn(0, pages - 1) * perPage
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rowH = maxHeight / 6
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (col in 0..1) {
                Column(Modifier.weight(1f)) {
                    for (k in 0 until 6) {
                        val idx = from + col * 6 + k
                        if (idx < n) {
                            PlayerRow(idx, s, ctx, Modifier.fillMaxWidth().height(rowH - 4.dp))
                            Spacer(Modifier.height(4.dp))
                        } else Spacer(Modifier.height(rowH))
                    }
                }
            }
        }
        if (pages > 1) {
            Text(
                "PÁG ${page + 1}/$pages", color = Color.White, fontSize = 12.sp,
                modifier = Modifier.align(Alignment.BottomEnd).background(Color(0x99000000)).padding(horizontal = 6.dp)
            )
        }
    }
}

@Composable
private fun PlayerRow(i: Int, s: GameState, ctx: RowCtx, modifier: Modifier) {
    val p = s.players[i]
    val out = s.config.mode == GameMode.GUERRA && (s.aux.getOrNull(i) ?: 1) <= 0
    val active = i == s.current && s.phase != Phase.WINNER && !out
    val bg = when {
        out -> Brush.horizontalGradient(listOf(Color(0xFF424242), Color(0xFF616161)))
        active -> Brush.horizontalGradient(listOf(Pal.RedA, Pal.RedB))
        else -> Brush.horizontalGradient(listOf(Pal.BlueA, Pal.BlueB))
    }
    val shape = RoundedCornerShape(6.dp)
    BoxWithConstraints(
        modifier.clip(shape).background(bg)
            .border(if (active) 3.dp else 1.dp, if (active) Color.White else Color(0x55FFFFFF), shape)
    ) {
        val h = maxHeight
        val fs = minOf(h.value * 0.62f, maxWidth.value * 0.2f).sp
        val nm = ctx.names.getOrNull(i)
        Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(58.dp)) {
                Text("${if (s.config.teamSize > 1) "E" else "J"}${i + 1}", color = Pal.Cyan, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1)
                if (nm != null && !nm.startsWith("JUGADOR ")) {
                    Text(nm.take(8), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                } else {
                    Text("R${p.frogs}", color = Pal.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Box(Modifier.size(h * 0.82f)) {
                val f = ctx.face(i)
                PlayerAvatar(f.avatar, f.photo, Modifier.fillMaxSize())
                val pf = ctx.pfx
                if (pf != null && pf.player == i) FaceFrame(pf.kind, frameFile(ctx.frames, pf.kind), Modifier.fillMaxSize())
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                OutlinedText(
                    if (out) "OUT" else p.score.toString(),
                    color = when { active -> Color.White; out -> Color(0xFFBDBDBD); p.score < 0 -> Color(0xFFFF5252); else -> Pal.Neon },
                    outline = Color(0xFF002200), fontSize = fs
                )
            }
        }
    }
}

// ------------------------------------------------------------------ zona central

@Composable
private fun CenterZone(fx: UiFx?, frames: Map<String, File>) {
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(Color(0x66000000)),
        contentAlignment = Alignment.Center
    ) {
        NeonRingsLogo()
        if (fx != null) FxOverlay(fx, frames)
    }
}

@Composable
private fun NeonRingsLogo() {
    val inf = rememberInfiniteTransition(label = "rings")
    val rot by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "r")
    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize(0.9f)) {
            val cols = listOf(Color(0xFF00E5FF), Color(0xFFD500F9), Color(0xFF76FF03))
            for (k in 0 until 3) {
                val r = size.minDimension * (0.48f - 0.1f * k)
                rotate(if (k % 2 == 0) rot else -rot * 1.4f) {
                    drawArc(cols[k], 0f, 250f, false, Offset(center.x - r, center.y - r),
                        androidx.compose.ui.geometry.Size(2 * r, 2 * r), style = Stroke(8.dp.toPx()))
                }
            }
        }
        Text("BOLIRANA\nSMART", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    }
}

private data class Particle(val angle: Float, val speed: Float, val hue: Float)

@Composable
private fun FxOverlay(fx: UiFx, frames: Map<String, File>) {
    key(fx.id) {
        val prog = remember { Animatable(0f) }
        val pop = remember { Animatable(0.3f) }
        val particles = remember { List(40) { Particle(Random.nextFloat() * 6.2832f, 0.3f + Random.nextFloat() * 0.7f, Random.nextFloat() * 360f) } }
        LaunchedEffect(Unit) { prog.animateTo(1f, tween(2000, easing = LinearEasing)) }
        LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 300f)) }
        val titleColor = when (fx.kind) {
            FxKind.BLANCO, FxKind.BLANQUEADA, FxKind.DEVUELTO, FxKind.BUST, FxKind.VIDA -> Color(0xFFFF5252)
            FxKind.DESHECHO -> Pal.Cyan
            FxKind.MONONA -> Color(0xFFFF4081)
            else -> Pal.Gold
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (fx.anim != null) UserAnimation(fx.anim, Modifier.fillMaxSize().padding(6.dp))
            if (fx.kind !in listOf(FxKind.BLANCO, FxKind.BLANQUEADA, FxKind.DEVUELTO, FxKind.DESHECHO, FxKind.BUST, FxKind.VIDA)) {
                Canvas(Modifier.fillMaxSize()) {
                    val p = prog.value
                    particles.forEach {
                        val d = it.speed * p * size.minDimension * 0.6f
                        drawCircle(
                            Color.hsv(it.hue, 0.9f, 1f).copy(alpha = (1f - p).coerceIn(0f, 1f)),
                            8.dp.toPx() * (1f - p * 0.5f),
                            Offset(center.x + cos(it.angle) * d, center.y + sin(it.angle) * d)
                        )
                    }
                }
            }
            Column(Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }, horizontalAlignment = Alignment.CenterHorizontally) {
                val art = Modifier.size(90.dp)
                if (fx.anim == null) {
                    if (fx.face != null && fx.frame != null) {
                        FramedFace(fx.face, fx.frame, frames, Modifier.size(100.dp))
                    } else when (fx.kind) {
                        FxKind.RANA_GRANDE, FxKind.RANA_PEQUENA -> FrogArt(art)
                        FxKind.BOTELLA -> BottleArt(art)
                        FxKind.RULETA -> RouletteArt(art)
                        FxKind.MONONA, FxKind.STRIKE -> CrownArt(art)
                        else -> {}
                    }
                }
                OutlinedText(fx.title, titleColor, Color.Black, 30.sp)
                Text(fx.subtitle, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TurnChangeOverlay(next: Int, anim: File?, name: String) {
    val inf = rememberInfiniteTransition(label = "turn")
    val a by inf.animateFloat(0.6f, 1f, infiniteRepeatable(tween(400), RepeatMode.Reverse), label = "a")
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (anim != null) UserAnimation(anim, Modifier.size(220.dp)) else FrogArt(Modifier.size(110.dp), playerColor(next))
            OutlinedText("CAMBIANDO DE JUGADOR", Pal.Gold.copy(alpha = a), Color(0xFFB71C1C), 52.sp)
            Spacer(Modifier.height(8.dp))
            Text("TURNO DE $name", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
        }
    }
}
