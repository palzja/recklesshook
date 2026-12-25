package com.reckless.chessmodule.engine

import java.util.Random

/** One engine line offered to [HumanizeSelector]. Scores are from the side to move. */
data class HumanizeLine(
    val uci: String,
    val multipv: Int,
    val cp: Int? = null,
    val mateIn: Int? = null
)

/** A chosen line, the centipawn loss it accepted against the best line, and its draw weight. */
data class HumanizePick(
    val uci: String,
    val lossCp: Int,
    val weight: Int
)

/**
 * Picks a playable move instead of always the engine's top line, so the suggestion looks like a
 * human choice. Only lines within [HumanizePick.lossCp] <= `maxLossCp` of the best line are
 * eligible, and the best line stays the most likely one.
 *
 * Deterministic for a given (lines, maxLossCp, seed): the same position always yields the same
 * suggestion, so the arrow does not jump while the engine keeps deepening.
 *
 * Pure Kotlin, no Android types: unit tested on the JVM.
 */
object HumanizeSelector {

    /** Mate scores mapped onto the centipawn scale; far above any real evaluation. */
    private const val MATE_SCALE = 100_000

    fun pick(lines: List<HumanizeLine>, maxLossCp: Int, seed: Int): HumanizePick? {
        val usable = lines
            .filter { it.uci.isNotBlank() }
            .sortedBy { it.multipv }
        if (usable.isEmpty()) return null

        val reference = scoreOf(usable.first()) ?: return null
        val limit = maxLossCp.coerceAtLeast(0)

        val candidates = usable.mapNotNull { line ->
            val value = scoreOf(line) ?: return@mapNotNull null
            val loss = (reference - value).coerceAtLeast(0)
            if (loss > limit) null else HumanizePick(line.uci, loss, limit - loss + 1)
        }
        if (candidates.isEmpty()) return HumanizePick(usable.first().uci, 0, 1)

        val total = candidates.sumOf { it.weight }
        var roll = Random(seed.toLong()).nextInt(total)
        for (candidate in candidates) {
            roll -= candidate.weight
            if (roll < 0) return candidate
        }
        return candidates.last()
    }

    /** Maps a line score onto one comparable centipawn scale (mate included). */
    internal fun scoreOf(line: HumanizeLine): Int? {
        line.cp?.let { return it }
        val mate = line.mateIn ?: return null
        val magnitude = MATE_SCALE - kotlin.math.abs(mate)
        return if (mate > 0) magnitude else -magnitude
    }
}
