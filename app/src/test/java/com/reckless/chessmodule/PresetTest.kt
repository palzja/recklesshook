package com.reckless.chessmodule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetTest {

    @Test
    fun `every preset matches its own tuning`() {
        for (preset in Preset.entries) {
            assertEquals(preset, Preset.matching(preset.tuning))
        }
    }

    @Test
    fun `hand edited tuning matches no preset`() {
        val edited = Preset.BALANCED.tuning.copy(moveTimeMs = 777)
        assertNull(Preset.matching(edited))
    }

    @Test
    fun `natural preset enables humanize with at least two candidates`() {
        val tuning = Preset.NATURAL.tuning
        assertTrue(tuning.humanize)
        assertTrue(tuning.multiPv >= 2)
        assertTrue(tuning.maxLossCp in Config.MIN_MAX_LOSS_CP..Config.MAX_MAX_LOSS_CP)
    }

    @Test
    fun `preset values stay inside config bounds`() {
        for (preset in Preset.entries) {
            val t = preset.tuning
            assertTrue(preset.name, t.moveTimeMs in Config.MIN_MOVE_TIME_MS..Config.MAX_MOVE_TIME_MS)
            assertTrue(preset.name, t.depth in Config.MIN_DEPTH..Config.MAX_DEPTH)
            assertTrue(preset.name, t.multiPv in Config.MIN_MULTI_PV..Config.MAX_MULTI_PV)
            assertTrue(preset.name, t.threads in Config.MIN_THREADS..Config.MAX_THREADS)
            assertTrue(preset.name, t.maxLossCp in Config.MIN_MAX_LOSS_CP..Config.MAX_MAX_LOSS_CP)
        }
    }
}
