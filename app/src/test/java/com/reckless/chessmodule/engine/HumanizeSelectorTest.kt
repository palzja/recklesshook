package com.reckless.chessmodule.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HumanizeSelectorTest {

    private fun lines(vararg cp: Int): List<HumanizeLine> =
        cp.mapIndexed { index, value ->
            HumanizeLine(uci = "a1b${index + 1}", multipv = index + 1, cp = value)
        }

    @Test
    fun `max loss zero only allows lines tied with the best`() {
        val distinct = lines(30, 20, 10)
        repeat(50) { seed ->
            assertEquals("a1b1", HumanizeSelector.pick(distinct, 0, seed)?.uci)
        }
        // Tied lines are all zero loss, so any of them is a valid zero-loss suggestion.
        val tied = lines(30, 30)
        repeat(50) { seed ->
            val pick = HumanizeSelector.pick(tied, 0, seed)
            assertNotNull(pick)
            assertEquals(0, pick!!.lossCp)
        }
    }

    @Test
    fun `same input and seed always give the same pick`() {
        val input = lines(20, 15, 10)
        repeat(25) { seed ->
            val first = HumanizeSelector.pick(input, 80, seed)
            val second = HumanizeSelector.pick(input, 80, seed)
            assertEquals(first, second)
        }
    }

    @Test
    fun `never returns a line worse than max loss`() {
        val input = lines(100, -50, -400)
        repeat(200) { seed ->
            val pick = HumanizeSelector.pick(input, 50, seed)
            assertNotNull(pick)
            assertTrue("picked ${pick!!.uci} with loss ${pick.lossCp}", pick.lossCp <= 50)
            assertEquals("a1b1", pick.uci)
        }
    }

    @Test
    fun `loss is measured against the first line and clamped at zero`() {
        val pick = HumanizeSelector.pick(lines(40, 10, 0), 100, 7)
        assertNotNull(pick)
        assertTrue(pick!!.lossCp in 0..100)
    }

    @Test
    fun `best line wins most of the time but not always`() {
        val input = lines(0, -50)
        var best = 0
        var second = 0
        repeat(1000) { seed ->
            when (HumanizeSelector.pick(input, 100, seed)?.uci) {
                "a1b1" -> best++
                "a1b2" -> second++
            }
        }
        // Weights are 101 and 51, so the best line wins roughly two thirds of the time.
        assertTrue("best=$best second=$second", best > 600)
        assertTrue("best=$best second=$second", second > 100)
    }

    @Test
    fun `empty input returns null and blank uci is ignored`() {
        assertNull(HumanizeSelector.pick(emptyList(), 50, 1))
        assertNull(HumanizeSelector.pick(listOf(HumanizeLine("", 1, cp = 0)), 50, 1))
    }

    @Test
    fun `faster mate outranks a slower mate`() {
        val faster = HumanizeLine("a1b1", 1, mateIn = 2)
        val slower = HumanizeLine("a1b2", 2, mateIn = 5)
        assertTrue(HumanizeSelector.scoreOf(faster)!! > HumanizeSelector.scoreOf(slower)!!)
        val pick = HumanizeSelector.pick(listOf(faster, slower), 50, 1)
        assertNotNull(pick)
        assertTrue(pick!!.uci == "a1b1" || pick.uci == "a1b2")
    }
}
