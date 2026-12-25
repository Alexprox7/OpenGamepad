package org.opengamepad.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TriggerPullTest {
    private val pull = TriggerPull(length = 100f, slack = 10f).apply { down(500f) }

    @Test
    fun fullAtTheTouchAndUntilTheSlackIsOver() {
        assertEquals(1f, pull.value, 0f)
        assertFalse(pull.move(510f))
        assertEquals(1f, pull.value, 0f)
    }

    @Test
    fun downEasesAndUpGivesBack() {
        pull.move(560f)
        assertEquals(.5f, pull.value, .001f)
        pull.move(535f)
        assertEquals(.75f, pull.value, .001f)
    }

    @Test
    fun turningBackAnswersAtOnceBeyondBothEnds() {
        pull.move(900f)
        assertEquals(0f, pull.value, 0f)
        pull.move(850f)
        assertEquals(.5f, pull.value, .001f)
        pull.move(300f)
        assertEquals(1f, pull.value, 0f)
        pull.move(360f)
        assertEquals(.5f, pull.value, .001f)
    }

    @Test
    fun anEndIsFeltOnceEvenIfTheFingerTrembles() {
        assertFalse(pull.move(560f))
        assertTrue(pull.move(610f))
        assertFalse(pull.move(607f))
        assertFalse(pull.move(610f))
        assertFalse(pull.move(560f))
        assertTrue(pull.move(500f))
    }

    @Test
    fun aFastDragFeelsTheOtherEndToo() {
        assertTrue(pull.move(700f))
        assertTrue(pull.move(500f))
    }

    @Test
    fun aNewTouchStartsFull() {
        pull.move(700f)
        pull.down(200f)
        assertEquals(1f, pull.value, 0f)
        assertFalse(pull.move(199f))
    }
}
