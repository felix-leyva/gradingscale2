package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals

private const val GAP = 10

class PlaceCoachMarkBubbleTest {
    private val safeArea = IntRect(left = 5, top = 20, right = 405, bottom = 820)
    private val bubble = IntSize(width = 200, height = 100)

    private fun place(target: IntRect, area: IntRect = safeArea) = placeCoachMarkBubble(target, bubble, area, GAP)

    @Test
    fun below_isTheFirstChoice_centredOnTheTarget() =
        assertEquals(IntOffset(100, 210), place(IntRect(left = 150, top = 150, right = 250, bottom = 200)))

    @Test
    fun atTheSides_theBubbleStaysInTheSafeArea() {
        assertEquals(IntOffset(5, 210), place(IntRect(left = 5, top = 150, right = 45, bottom = 200)))
        assertEquals(IntOffset(205, 210), place(IntRect(left = 365, top = 150, right = 405, bottom = 200)))
    }

    /** Below fits to the pixel, and with one pixel less it goes above. */
    @Test
    fun above_isUsedOnlyWhenBelowDoesNotFit() {
        assertEquals(IntOffset(100, 720), place(IntRect(left = 150, top = 660, right = 250, bottom = 710)))
        assertEquals(IntOffset(100, 551), place(IntRect(left = 150, top = 661, right = 250, bottom = 711)))
    }

    /** A rail fills the height, so only a side is left. */
    @Test
    fun beside_isUsedForATargetAsHighAsTheWindow() {
        val wide = IntRect(left = 0, top = 0, right = 800, bottom = 600)
        assertEquals(IntOffset(90, 250), place(IntRect(left = 0, top = 0, right = 80, bottom = 600), wide))
        assertEquals(IntOffset(510, 250), place(IntRect(left = 720, top = 0, right = 800, bottom = 600), wide))
    }

    /** The button must stay reachable, so the bubble rather covers the target, on the side with the least missing. */
    @Test
    fun withoutRoomAnywhere_theBubbleCoversTheTargetButStaysInside() {
        val small = IntRect(left = 0, top = 0, right = 300, bottom = 200)
        assertEquals(IntOffset(50, 100), place(IntRect(left = 0, top = 0, right = 300, bottom = 120), small))
        assertEquals(IntOffset(50, 0), place(IntRect(left = 0, top = 80, right = 300, bottom = 200), small))
    }

    @Test
    fun aBubbleLargerThanTheSafeArea_startsAtItsCorner() =
        assertEquals(IntOffset(5, 5), place(IntRect(40, 40, 60, 60), area = IntRect(left = 5, top = 5, right = 105, bottom = 85)))
}
