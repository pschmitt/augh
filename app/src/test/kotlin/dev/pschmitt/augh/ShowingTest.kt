package dev.pschmitt.augh

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShowingTest {
    @Test
    fun aPhoneIsHeldUprightSidewaysOrNeither() {
        listOf(0, 20, 345).forEach { assertEquals(false, heldSideways(it)) }
        listOf(90, 75, 270, 290).forEach { assertEquals(true, heldSideways(it)) }
        // On its way, upside down, or flat on a table (-1)
        listOf(45, 180, 315, -1).forEach { assertNull(heldSideways(it)) }
    }

    @Test
    fun onlyAPhoneSeenUprightBeforeIsBeingTurned() {
        val tracker = TurnTracker()
        assertFalse("opened sideways", tracker.turned(true))
        assertFalse(tracker.turned(true))
        assertTrue("turned back", tracker.turned(false))
        assertTrue("and sideways", tracker.turned(true))
    }

    @Test
    fun pagesStopAtTheEndsUnlessTheyLoop() {
        assertEquals(2, pageIndexAfterMove(2, 1, 3, false))
        assertEquals(0, pageIndexAfterMove(2, 1, 3, true))
        assertEquals(0, pageIndexAfterMove(0, -1, 3, false))
        assertEquals(2, pageIndexAfterMove(0, -1, 3, true))
    }

    @Test
    fun blinkingNeverOutrunsTheScreen() {
        val look = Look(animation = AnimationStyle.STROBE, blinkRateHz = 10f)
        assertEquals(50, pulseDurationMillis(look, 60f))
        assertEquals(100, pulseDurationMillis(look, 10f))
        assertEquals(1000, pulseDurationMillis(look.copy(blinkRateHz = 0.1f), 60f))
        assertEquals(220, pulseDurationMillis(Look(animation = AnimationStyle.INVERT), 60f))
    }
}
