package com.bolirana.smart.domain

data class Match(val a: Int?, val b: Int?, val winner: Int? = null)

/** Cuadro de eliminación directa para 4, 8 o 16 jugadores. */
data class Bracket(val rounds: List<List<Match>>, val champion: Int? = null) {

    fun current(): Pair<Int, Int>? {
        rounds.forEachIndexed { ri, r ->
            r.forEachIndexed { mi, m -> if (m.a != null && m.b != null && m.winner == null) return ri to mi }
        }
        return null
    }

    fun withWinner(r: Int, m: Int, w: Int): Bracket {
        val rs = rounds.map { it.toMutableList() }
        rs[r][m] = rs[r][m].copy(winner = w)
        if (r + 1 < rs.size) {
            val nm = rs[r + 1][m / 2]
            rs[r + 1][m / 2] = if (m % 2 == 0) nm.copy(a = w) else nm.copy(b = w)
            return Bracket(rs.map { it.toList() })
        }
        return Bracket(rs.map { it.toList() }, champion = w)
    }

    fun isFinal(r: Int) = r == rounds.lastIndex

    companion object {
        fun create(n: Int): Bracket {
            val ids = (0 until n).shuffled()
            val first = ids.chunked(2).map { Match(it[0], it[1]) }
            val rounds = ArrayList<List<Match>>()
            rounds += first
            var cnt = first.size / 2
            while (cnt >= 1) { rounds += List(cnt) { Match(null, null) }; cnt /= 2 }
            return Bracket(rounds)
        }

        fun roundName(matches: Int) = when (matches) {
            1 -> "FINAL"; 2 -> "SEMIFINAL"; 4 -> "CUARTOS"; else -> "OCTAVOS"
        }
    }
}
