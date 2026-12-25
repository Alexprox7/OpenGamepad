package org.opengamepad.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ChimeTest {
    private val steps = (1..5).map { chime(it) }

    @Test fun `every step goes higher than the one before and the last is the highest`() {
        val tops = steps.map { s -> s.maxOf { it.hz } }
        assertEquals(tops.sorted().distinct(), tops)
    }

    @Test fun `the fourth step leads by a semitone into the last note, an octave above the first`() {
        val end = steps[4].last().hz
        assertEquals(1.0595, end / steps[3].last().hz, .001)
        assertEquals(2.0, end / steps[0].first().hz, .001)
    }

    @Test fun `the last note rings the longest`() =
        assertTrue(steps[4].last().fade < steps.dropLast(1).flatten().minOf { it.fade })

    @Test fun `the sound never clips and ends in silence`() = steps.forEach { s ->
        val pcm = samples(s)
        assertTrue(pcm.maxOf { abs(it.toInt()) } < Short.MAX_VALUE)
        assertTrue(pcm.takeLast(20).all { abs(it.toInt()) < 200 })
    }

    @Test fun `the welcome is silent`() = assertTrue(chime(0).isEmpty())
}
