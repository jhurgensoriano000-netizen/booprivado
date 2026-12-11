package com.bolirana.smart.domain

import com.bolirana.smart.data.AdminSettings
import com.bolirana.smart.data.GameConfig
import com.bolirana.smart.data.GameMode
import com.bolirana.smart.data.TurnMode
import com.bolirana.smart.util.Constants
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Phase { PLAYING, TURN_CHANGE, WINNER }

/** En Guerra "score" = vidas; en Escalera = escalones; en Bolibolos = puntaje de boliche. */
data class Player(val id: Int, val score: Int = 0, val frogs: Int = 0)

/** code '0' = blanco (bola perdida o hueco que no cuenta). */
data class Throw(val code: Char, val points: Int)

data class GameState(
    val config: GameConfig,
    val players: List<Player>,
    val current: Int,
    val rounds: List<List<Throw>>,
    val phase: Phase,
    val winners: List<Int> = emptyList(),
    val partners: List<Int> = emptyList(),   // Gallo Tapado
    val wonByMonona: Boolean = false,
    val aux: List<Int> = emptyList(),        // Guerra: vidas | Escalera: escalón actual
    val roundPts: List<Int> = emptyList(),   // Guerra: puntos de la ronda por jugador (-1 = aún no juega)
    val bowl: List<Bowl> = emptyList(),      // Bolibolos
    val ladder: List<Char> = emptyList(),    // Escalera: objetivos en orden
    val turns: List<Int> = emptyList()       // turnos ya jugados por cada jugador/equipo (rota los integrantes)
) {
    val round: List<Throw> get() = rounds[current]
    val turnPoints: Int get() = round.sumOf { it.points }
    val balines: Int get() = round.size
    val malas: Int get() = round.count { it.code == '0' }
    /** Escalera: hueco que debe embocar el jugador activo. */
    val target: Char? get() = ladder.getOrNull(aux.getOrNull(current) ?: -1)
}

sealed class GameFx {
    data class Hit(val code: Char, val points: Int, val player: Int, val tn: Int = 0) : GameFx()
    data class Miss(val player: Int) : GameFx()
    data class Blanqueada(val player: Int, val penalty: Int, val tn: Int = 0) : GameFx()
    data class Monona(val player: Int, val tn: Int = 0) : GameFx()          // victoria instantánea (clásica)
    data class TejoMonona(val player: Int, val tn: Int = 0) : GameFx()      // Bolitejo: rana + botella en la ronda
    data class Strike(val player: Int, val tn: Int = 0) : GameFx()          // Bolibolos: moñona
    data class Spare(val player: Int) : GameFx()           // Bolibolos: media moñona
    data class Bust(val player: Int) : GameFx()            // 21: estalló
    data class LifeLost(val players: List<Int>) : GameFx() // Guerra
    data class Eliminated(val player: Int) : GameFx()
    data class StepUp(val player: Int, val step: Int, val total: Int) : GameFx()
    data class Overshoot(val player: Int) : GameFx()
    data class TurnChange(val next: Int) : GameFx()
    data class Winner(val players: List<Int>) : GameFx()
    data object Undo : GameFx()
}

class GameEngine(private val adminProvider: () -> AdminSettings) {

    private val _state = MutableStateFlow<GameState?>(null)
    val state: StateFlow<GameState?> = _state.asStateFlow()

    private val _fx = MutableSharedFlow<GameFx>(extraBufferCapacity = 32)
    val fx: SharedFlow<GameFx> = _fx.asSharedFlow()

    private val history = ArrayDeque<GameState>()

    fun start(config: GameConfig) {
        history.clear()
        val n = config.players
        val mode = config.mode
        _state.value = GameState(
            config = config,
            players = List(n) { Player(it, score = if (mode == GameMode.GUERRA) config.target else 0) },
            current = 0,
            rounds = List(n) { emptyList() },
            phase = Phase.PLAYING,
            partners = if (config.galloTapado && mode == GameMode.CLASICA) makePartners(n) else emptyList(),
            aux = when (mode) {
                GameMode.GUERRA -> List(n) { config.target }
                GameMode.ESCALERA -> List(n) { 0 }
                else -> emptyList()
            },
            roundPts = if (mode == GameMode.GUERRA) List(n) { -1 } else emptyList(),
            bowl = if (mode == GameMode.BOLIBOLOS) List(n) { Bowl() } else emptyList(),
            ladder = if (mode == GameMode.ESCALERA) ModeRules.ladderOf(adminProvider()) else emptyList(),
            turns = List(n) { 0 }
        )
    }

    fun onHole(code: Char) = throwBall(code)
    fun onBlank() = throwBall('0')

    fun undo() {
        val prev = history.removeLastOrNull() ?: return
        _state.value = prev
        emit(GameFx.Undo)
    }

    fun forceTurn() {
        val s = _state.value ?: return
        when (s.phase) {
            Phase.TURN_CHANGE -> endTurnBanner()
            Phase.PLAYING -> {
                pushHistory(s)
                when (s.config.mode) {
                    GameMode.BOLIBOLOS -> forceBowling(s)
                    GameMode.GUERRA -> finishWarTurn(s, s.current, s.rounds[s.current])
                    else -> {
                        val rounds = s.rounds.toMutableList().also { it[s.current] = emptyList() }
                        passTurn(s.copy(rounds = rounds))
                    }
                }
            }
            Phase.WINNER -> {}
        }
    }

    fun endTurnBanner() {
        val s = _state.value ?: return
        if (s.phase == Phase.TURN_CHANGE) _state.value = s.copy(phase = Phase.PLAYING)
    }

    // ================================================================ lanzamientos

    private fun throwBall(code: Char) {
        val s0 = _state.value ?: return
        if (s0.phase != Phase.PLAYING) return
        val admin = adminProvider()
        pushHistory(s0)
        when (s0.config.mode) {
            GameMode.BOLIBOLOS -> throwBowling(s0, code, admin)
            GameMode.ESCALERA -> throwLadder(s0, code)
            GameMode.GUERRA -> throwWar(s0, code, admin)
            GameMode.VEINTIUNO -> throw21(s0, code, admin)
            GameMode.BOLITEJO -> throwTejo(s0, code, admin)
            else -> throwClassic(s0, code, admin)   // CLASICA, RANASOS y duelos del CAMPEONATO
        }
    }

    // ---------------------------------------------------------------- clásica / ranasos

    private fun throwClassic(s0: GameState, code0: Char, admin: AdminSettings) {
        val mode = s0.config.mode
        val allowed = mode != GameMode.RANASOS || code0 == 'R' || code0 == 'r' || (admin.ranasosBotellas && code0 == 'B')
        val code = if (code0 != '0' && !allowed) '0' else code0   // Ranasos: otro hueco = tiro fallido

        val cur = s0.current
        val pts = if (code == '0') 0 else pointsFor(code, admin)
        val prev = if (s0.rounds[cur].size >= 6) emptyList() else s0.rounds[cur]
        val rd = prev + Throw(code, pts)
        val rounds = s0.rounds.toMutableList().also { it[cur] = rd }
        val players = s0.players.toMutableList()
        val isFrog = code == 'R' || code == 'r'
        players[cur] = players[cur].copy(score = players[cur].score + pts, frogs = players[cur].frogs + if (isFrog) 1 else 0)
        var s = s0.copy(players = players.toList(), rounds = rounds.toList())

        if (code == '0') emit(GameFx.Miss(cur)) else emit(GameFx.Hit(code, pts, cur, s0.turns.getOrElse(cur) { 0 }))

        if (rd.size == 6 && s.config.monona && mode == GameMode.CLASICA && isMonona(rd)) {
            val w = teamOf(s, cur)
            _state.value = s.copy(phase = Phase.WINNER, winners = w, wonByMonona = true)
            emit(GameFx.Monona(cur, s0.turns.getOrElse(cur) { 0 })); emit(GameFx.Winner(w))
            return
        }

        if (rd.size == 6 && s.config.blanqueada && rd.all { it.code == '0' }) {
            players[cur] = players[cur].copy(score = players[cur].score - admin.blanqueadaPenalty)
            s = s.copy(players = players.toList())
            emit(GameFx.Blanqueada(cur, admin.blanqueadaPenalty, s0.turns.getOrElse(cur) { 0 }))
        }

        var overshoot = false
        val team = teamScore(s, cur)
        if (admin.exactRule && team > s.config.target) {
            players[cur] = players[cur].copy(score = players[cur].score - rd.sumOf { it.points })
            rounds[cur] = emptyList()
            s = s.copy(players = players.toList(), rounds = rounds.toList())
            overshoot = true
            emit(GameFx.Overshoot(cur))
        } else if (team >= s.config.target) {
            declareWinner(s, teamOf(s, cur))
            return
        }
        endThrow(s, rd.size, overshoot)
    }

    // ---------------------------------------------------------------- 21

    private fun throw21(s0: GameState, code: Char, admin: AdminSettings) {
        val cur = s0.current
        val target = s0.config.target
        val scale = (target / 21).coerceAtLeast(1)
        val pts = if (code == '0') 0 else ModeRules.value21(code, admin) * scale
        val prev = if (s0.rounds[cur].size >= 6) emptyList() else s0.rounds[cur]
        val rd = prev + Throw(code, pts)
        val rounds = s0.rounds.toMutableList().also { it[cur] = rd }
        val players = s0.players.toMutableList()
        val newScore = players[cur].score + pts
        if (code == '0') emit(GameFx.Miss(cur)) else emit(GameFx.Hit(code, pts, cur, s0.turns.getOrElse(cur) { 0 }))

        when {
            newScore == target -> {
                players[cur] = players[cur].copy(score = newScore)
                declareWinner(s0.copy(players = players.toList(), rounds = rounds.toList()), listOf(cur))
            }
            newScore > target -> {   // estalló
                players[cur] = players[cur].copy(score = if (admin.bustCheckpoint) 15 * scale else 0)
                rounds[cur] = emptyList()
                emit(GameFx.Bust(cur))
                passTurn(s0.copy(players = players.toList(), rounds = rounds.toList()))
            }
            else -> {
                players[cur] = players[cur].copy(score = newScore)
                endThrow(s0.copy(players = players.toList(), rounds = rounds.toList()), rd.size, false)
            }
        }
    }

    // ---------------------------------------------------------------- bolitejo

    private fun throwTejo(s0: GameState, code: Char, admin: AdminSettings) {
        val cur = s0.current
        val pts = if (code == '0') 0 else ModeRules.valueTejo(code, admin)
        val prev = if (s0.rounds[cur].size >= 6) emptyList() else s0.rounds[cur]
        val rd = prev + Throw(code, pts)
        val rounds = s0.rounds.toMutableList().also { it[cur] = rd }
        val players = s0.players.toMutableList()
        players[cur] = players[cur].copy(score = players[cur].score + pts)
        val s = s0.copy(players = players.toList(), rounds = rounds.toList())
        if (code == '0') emit(GameFx.Miss(cur)) else emit(GameFx.Hit(code, pts, cur, s0.turns.getOrElse(cur) { 0 }))

        val hadBoth = prev.any { it.code == 'R' } && prev.any { it.code == 'B' }
        val hasBoth = rd.any { it.code == 'R' } && rd.any { it.code == 'B' }
        if (hasBoth && !hadBoth) emit(GameFx.TejoMonona(cur, s0.turns.getOrElse(cur) { 0 }))   // 6 + 3 = 9

        if (players[cur].score >= s.config.target) declareWinner(s, listOf(cur))
        else endThrow(s, rd.size, false)
    }

    // ---------------------------------------------------------------- bolibolos

    private fun throwBowling(s0: GameState, code: Char, admin: AdminSettings) {
        val cur = s0.current
        val b0 = s0.bowl[cur]
        val inf = Bowling.info(b0.rolls)
        if (inf.finished) { passTurn(s0); return }

        val pinsBall = if (code == '0') 0 else Bowling.pinsFor(code, admin)
        val strikeHole = code == 'R' || code == 'r'
        val standing = inf.standing
        val down = if (strikeHole) standing else minOf(standing, b0.pins + pinsBall)
        val balls = b0.balls + 1
        val rounds = s0.rounds.toMutableList().also { it[cur] = it[cur] + Throw(code, pinsBall) }
        if (code == '0') emit(GameFx.Miss(cur)) else emit(GameFx.Hit(code, pinsBall, cur, s0.turns.getOrElse(cur) { 0 }))

        val bowl = s0.bowl.toMutableList()
        val attemptDone = down >= standing || balls >= 3
        if (!attemptDone) {
            bowl[cur] = Bowl(b0.rolls, balls, down)
            _state.value = s0.copy(rounds = rounds.toList(), bowl = bowl.toList())
            return
        }
        val rolls = b0.rolls + down
        bowl[cur] = Bowl(rolls, 0, 0)
        if (down >= standing) { if (inf.first) emit(GameFx.Strike(cur, s0.turns.getOrElse(cur) { 0 })) else emit(GameFx.Spare(cur)) }
        finishBowlingTurn(s0, cur, rolls, inf, rounds, bowl)
    }

    private fun finishBowlingTurn(
        s0: GameState, cur: Int, rolls: List<Int>, before: Bowling.Info,
        rounds: List<List<Throw>>, bowl: List<Bowl>
    ) {
        val inf2 = Bowling.info(rolls)
        val players = s0.players.toMutableList()
        players[cur] = players[cur].copy(score = Bowling.score(rolls))
        val s = s0.copy(players = players.toList(), rounds = rounds, bowl = bowl)
        val frameDone = inf2.finished || inf2.frame != before.frame
        if (!frameDone) { _state.value = s; return }
        if (bowl.all { Bowling.info(it.rolls).finished }) {
            val max = players.maxOf { it.score }
            declareWinner(s, players.filter { it.score == max }.map { it.id })
            return
        }
        passTurn(s)
    }

    /** Fuerza el fin de la entrada: lo que falte cuenta como 0 pinos. */
    private fun forceBowling(s: GameState) {
        val cur = s.current
        val b = s.bowl[cur]
        val f = Bowling.info(b.rolls).frame
        var rolls = b.rolls + if (b.balls > 0) b.pins else 0
        repeat(4) {
            val i = Bowling.info(rolls)
            if (!i.finished && i.frame == f) rolls = rolls + 0
        }
        val bowl = s.bowl.toMutableList().also { it[cur] = Bowl(rolls, 0, 0) }
        val before = Bowling.info(b.rolls)
        finishBowlingTurn(s, cur, rolls, before, s.rounds, bowl)
    }

    // ---------------------------------------------------------------- guerra

    private fun throwWar(s0: GameState, code: Char, admin: AdminSettings) {
        val cur = s0.current
        val pts = if (code == '0') 0 else pointsFor(code, admin)
        val rd = s0.rounds[cur] + Throw(code, pts)
        val rounds = s0.rounds.toMutableList().also { it[cur] = rd }
        if (code == '0') emit(GameFx.Miss(cur)) else emit(GameFx.Hit(code, pts, cur, s0.turns.getOrElse(cur) { 0 }))
        val s = s0.copy(rounds = rounds.toList())
        if (rd.size >= 6) finishWarTurn(s, cur, rd) else _state.value = s
    }

    /** Al terminar el turno del último jugador vivo, pierde una vida el de menor puntaje (y quien blanqueó). */
    private fun finishWarTurn(s0: GameState, cur: Int, rd: List<Throw>) {
        val rp = s0.roundPts.toMutableList()
        rp[cur] = rd.sumOf { it.points }
        val aux = s0.aux.toMutableList()
        val alive = aux.indices.filter { aux[it] > 0 }
        var s = s0.copy(roundPts = rp.toList())

        if (alive.all { rp[it] >= 0 }) {
            val low = alive.minOf { rp[it] }
            val allTied = alive.all { rp[it] == low }
            val losers = LinkedHashSet<Int>()
            if (!allTied) alive.filter { rp[it] == low }.forEach { losers += it }
            if (s.config.blanqueada) alive.filter { rp[it] == 0 }.forEach { losers += it }
            val survivors = alive.filter { it !in losers || aux[it] - 1 > 0 }
            if (losers.isNotEmpty() && survivors.isNotEmpty()) {
                val dead = ArrayList<Int>()
                losers.forEach { aux[it] = aux[it] - 1; if (aux[it] <= 0) dead += it }
                emit(GameFx.LifeLost(losers.toList()))
                dead.forEach { emit(GameFx.Eliminated(it)) }
            }
            for (i in rp.indices) rp[i] = -1
            val players = s.players.mapIndexed { i, p -> p.copy(score = aux[i].coerceAtLeast(0)) }
            s = s.copy(players = players, aux = aux.toList(), roundPts = rp.toList())
            val left = aux.indices.filter { aux[it] > 0 }
            if (left.size == 1) { declareWinner(s, left); return }
        }
        passTurn(s)
    }

    // ---------------------------------------------------------------- escalera

    private fun throwLadder(s0: GameState, code: Char) {
        val cur = s0.current
        val step = s0.aux[cur]
        val target = s0.ladder.getOrNull(step)
        val hit = code != '0' && code == target
        val rd = s0.rounds[cur] + Throw(code, if (hit) 1 else 0)
        val rounds = s0.rounds.toMutableList().also { it[cur] = rd }
        val aux = s0.aux.toMutableList()
        val players = s0.players.toMutableList()
        if (hit) {
            aux[cur] = step + 1
            players[cur] = players[cur].copy(score = step + 1)
            emit(GameFx.StepUp(cur, step + 1, s0.ladder.size))
        } else emit(GameFx.Miss(cur))
        val s = s0.copy(players = players.toList(), rounds = rounds.toList(), aux = aux.toList())
        when {
            aux[cur] >= s0.ladder.size -> declareWinner(s, listOf(cur))
            rd.size >= 6 -> passTurn(s)
            else -> _state.value = s
        }
    }

    // ================================================================ utilidades

    private fun endThrow(s: GameState, roundSize: Int, forceEnd: Boolean) {
        val pass = s.config.turnMode == TurnMode.INTERCALADOS || roundSize >= 6 || forceEnd
        if (pass) passTurn(s) else _state.value = s
    }

    private fun declareWinner(s: GameState, winners: List<Int>) {
        _state.value = s.copy(phase = Phase.WINNER, winners = winners)
        emit(GameFx.Winner(winners))
    }

    private fun isOut(s: GameState, i: Int): Boolean = when (s.config.mode) {
        GameMode.GUERRA -> (s.aux.getOrNull(i) ?: 1) <= 0
        GameMode.BOLIBOLOS -> s.bowl.getOrNull(i)?.let { Bowling.info(it.rolls).finished } ?: false
        else -> false
    }

    private fun passTurn(s: GameState) {
        val n = s.players.size
        var next = (s.current + 1) % n
        var guard = 0
        while (isOut(s, next) && guard < n) { next = (next + 1) % n; guard++ }
        val seguidos = s.config.turnMode == TurnMode.SEGUIDOS || ModeRules.forcedSeguidos(s.config.mode)
        val rounds = s.rounds.toMutableList()
        if (seguidos || rounds[next].size >= 6) rounds[next] = emptyList()
        val turns = s.turns.toMutableList().also { if (s.current in it.indices) it[s.current] = it[s.current] + 1 }
        _state.value = s.copy(current = next, rounds = rounds, turns = turns, phase = if (seguidos) Phase.TURN_CHANGE else Phase.PLAYING)
        if (seguidos) emit(GameFx.TurnChange(next))
    }

    private fun isMonona(rd: List<Throw>) =
        rd.size == 6 && rd.count { it.code == 'R' || it.code == 'r' } == 1 && rd.none { it.code == '0' }

    private fun teamScore(s: GameState, p: Int): Int {
        val partner = s.partners.getOrNull(p) ?: -1
        return s.players[p].score + if (partner >= 0) s.players[partner].score else 0
    }

    private fun teamOf(s: GameState, p: Int): List<Int> {
        val partner = s.partners.getOrNull(p) ?: -1
        return if (partner >= 0) listOf(p, partner) else listOf(p)
    }

    private fun makePartners(n: Int): List<Int> {
        val ids = (0 until n).shuffled()
        val res = IntArray(n) { -1 }
        var i = 0
        while (i + 1 < ids.size) { res[ids[i]] = ids[i + 1]; res[ids[i + 1]] = ids[i]; i += 2 }
        return res.toList()
    }

    private fun pushHistory(s: GameState) {
        history.addLast(s)
        if (history.size > 30) history.removeFirst()
    }

    private fun emit(fx: GameFx) { _fx.tryEmit(fx) }

    companion object {
        fun pointsFor(code: Char, a: AdminSettings): Int = when (code) {
            'R' -> a.ranaGrande
            'r' -> a.ranaPequena
            'B' -> a.botella
            'U' -> a.ruletaOptions.randomOrNull() ?: 0
            else -> a.holePoints.getOrElse(Constants.SCORE_HOLES.indexOf(code)) { 0 }
        }
    }
}
