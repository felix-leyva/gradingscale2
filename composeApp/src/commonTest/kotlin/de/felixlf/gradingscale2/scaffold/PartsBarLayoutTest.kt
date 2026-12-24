package de.felixlf.gradingscale2.scaffold

import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class PartsBarLayoutTest {
    /** Not the first one is the widest, so its place in the list cannot decide. */
    private val words = persistentListOf(50, 80, 60)

    private fun layout(barWidth: Int, allowsIcons: Boolean = true) =
        PartsBarLayout.of(wordWidths = words, barWidth = barWidth, itemPadding = 10, iconWidth = 20, allowsIcons = allowsIcons)

    @Test
    fun items_areEqual_whileTheWidestFitsItsShare() {
        assertEquals(PartsBarLayout(showsIcons = true, itemWidths = persistentListOf(110, 110, 110)), layout(barWidth = 330))
        assertEquals(PartsBarLayout(showsIcons = true, itemWidths = persistentListOf(96, 126, 106)), layout(barWidth = 329))
    }

    @Test
    fun icons_leave_beforeAWordIsCut() {
        assertEquals(PartsBarLayout(showsIcons = true, itemWidths = persistentListOf(80, 110, 90)), layout(barWidth = 280))
        assertEquals(PartsBarLayout(showsIcons = false, itemWidths = persistentListOf(79, 109, 89)), layout(barWidth = 279))
    }

    @Test
    fun largeText_hasNoIcons_alsoWithRoom() {
        assertEquals(
            PartsBarLayout(showsIcons = false, itemWidths = persistentListOf(186, 216, 196)),
            layout(barWidth = 600, allowsIcons = false),
        )
    }

    @Test
    fun words_shareTheRest() {
        assertEquals(listOf(76, 106, 86), layout(barWidth = 270).itemWidths)
        assertEquals(listOf(69, 99, 79), layout(barWidth = 249).itemWidths)
        assertEquals(listOf(60, 90, 70), layout(barWidth = 220).itemWidths)
    }

    @Test
    fun tooNarrowABar_keepsTheProportions() {
        assertEquals(listOf(60, 90, 70), layout(barWidth = 100).itemWidths)
    }
}
