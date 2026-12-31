package de.felixlf.gradingscale2.uicomponents

import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SelectedLabelFontSizeTest {
    /** A word that is 5 px wide per sp, plus 3 px of fixed padding, so the width is not exactly linear in the size. */
    private val widestWordPx: (Float) -> Int = { sizeSp -> ceil(sizeSp * 5f + 3f).toInt() }

    @Test
    fun fitsAtScaledSize_keepsScaledSize() {
        // 24 sp → 123 px.
        assertEquals(24f, selectedLabelFontSize(scaledSp = 24f, floorSp = 12f, maxWidthPx = 123, widestWordPx = widestWordPx))
    }

    @Test
    fun tooWideAtScaledSize_shrinksToLargestFittingSizeAboveFloor() {
        val size = selectedLabelFontSize(scaledSp = 24f, floorSp = 12f, maxWidthPx = 92, widestWordPx = widestWordPx)

        // Estimate 24 × 92 / 123 ≈ 17.95 → 17.5 sp on the grid → 91 px fits; 18 sp → 93 px does not.
        assertEquals(17.5f, size)
        assertTrue(widestWordPx(size!!) <= 92)
    }

    @Test
    fun fitsOnlyAtFloor_clampsToFloor() {
        // 12 sp → 63 px fits exactly, 12.5 sp → 66 px does not.
        assertEquals(12f, selectedLabelFontSize(scaledSp = 24f, floorSp = 12f, maxWidthPx = 63, widestWordPx = widestWordPx))
    }

    @Test
    fun tooWideEvenAtFloor_null_labelHidden() {
        assertNull(selectedLabelFontSize(scaledSp = 24f, floorSp = 12f, maxWidthPx = 62, widestWordPx = widestWordPx))
    }

    @Test
    fun noFontScale_floorEqualsScaled_neverShrinks() {
        assertEquals(12f, selectedLabelFontSize(scaledSp = 12f, floorSp = 12f, maxWidthPx = 63, widestWordPx = widestWordPx))
        assertNull(selectedLabelFontSize(scaledSp = 12f, floorSp = 12f, maxWidthPx = 62, widestWordPx = widestWordPx))
    }
}
