package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CoachMarkCutOutTest {
    private val layer = Rect(left = 0f, top = 50f, right = 400f, bottom = 850f)

    private fun cutOut(target: Rect) = coachMarkCutOut(target, layer, room = 4f, topRoom = 8f)

    @Test
    fun theTarget_getsRoomAroundIt_seenFromTheLayer() =
        assertEquals(Rect(96f, 142f, 204f, 254f), cutOut(Rect(100f, 200f, 200f, 300f)))

    @Test
    fun atTheEdge_itEndsWithTheLayer() = assertEquals(Rect(0f, 0f, 400f, 14f), cutOut(Rect(0f, 40f, 400f, 60f)))

    @Test
    fun outsideOfTheLayer_thereIsNone() = assertNull(cutOut(Rect(100f, 900f, 200f, 950f)))
}
