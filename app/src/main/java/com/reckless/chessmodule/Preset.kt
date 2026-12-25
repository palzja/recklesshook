package com.reckless.chessmodule

/**
 * Engine-strength tuning that a [Preset] sets. Deliberately excludes overlay preferences:
 * a preset changes how hard the engine looks, never what the overlay draws.
 *
 * Kept free of Android and [Config] references so it can be unit tested on the JVM.
 */
data class EngineTuning(
    val moveTimeMs: Int,
    val depth: Int,
    val multiPv: Int,
    val threads: Int,
    val humanize: Boolean,
    val maxLossCp: Int
)

/**
 * One-tap engine profiles shown at the top of the settings screen.
 *
 * Depth stays 0 (time only) for every preset: a depth cap makes the engine stop early and
 * leave the move-time budget unused, and wall-clock time is the more predictable knob.
 */
enum class Preset(val label: String, val tuning: EngineTuning) {
    /** Bullet and blitz: one line, minimum time. */
    FAST("Cepat", EngineTuning(moveTimeMs = 300, depth = 0, multiPv = 1, threads = 1, humanize = false, maxLossCp = 50)),

    /** Default: two lines, one second. */
    BALANCED("Seimbang", EngineTuning(moveTimeMs = 1000, depth = 0, multiPv = 2, threads = 1, humanize = false, maxLossCp = 50)),

    /** Slow positions: three lines, two threads. */
    STRONG("Kuat", EngineTuning(moveTimeMs = 3000, depth = 0, multiPv = 3, threads = 2, humanize = false, maxLossCp = 50)),

    /** Human-like suggestion: three candidates, small eval loss allowed. */
    NATURAL("Halus", EngineTuning(moveTimeMs = 1500, depth = 0, multiPv = 3, threads = 1, humanize = true, maxLossCp = 50));

    companion object {
        /** Preset whose tuning matches exactly, or `null` when the values were edited by hand. */
        fun matching(tuning: EngineTuning): Preset? = entries.firstOrNull { it.tuning == tuning }
    }
}
