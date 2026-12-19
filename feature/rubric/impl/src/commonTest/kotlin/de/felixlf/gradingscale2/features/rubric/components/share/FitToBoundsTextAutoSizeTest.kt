package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FitToBoundsTextAutoSizeTest {
    @Test
    fun candidatesDescendFromMaxToMinInclusive() {
        val autoSize = FitToBoundsTextAutoSize(minFontSize = 7.sp, maxFontSize = 9.sp, stepSize = 0.5.sp)

        assertEquals(listOf(9.sp, 8.5.sp, 8.sp, 7.5.sp, 7.sp), autoSize.candidateFontSizes)
    }

    @Test
    fun minIsAlwaysTheLastCandidateWhenTheStepDoesNotDivideTheRange() {
        val autoSize = FitToBoundsTextAutoSize(minFontSize = 7.sp, maxFontSize = 8.sp, stepSize = 0.75.sp)

        assertEquals(listOf(8.sp, 7.25.sp, 7.sp), autoSize.candidateFontSizes)
    }

    @Test
    fun equalMinAndMaxYieldsASingleCandidate() {
        val autoSize = FitToBoundsTextAutoSize(minFontSize = 12.sp, maxFontSize = 12.sp, stepSize = 0.5.sp)

        assertEquals(listOf(12.sp), autoSize.candidateFontSizes)
    }

    @Test
    fun invalidRangesAreProgrammerErrors() {
        assertFailsWith<IllegalArgumentException> { FitToBoundsTextAutoSize(13.sp, 12.sp, 0.5.sp) }
        assertFailsWith<IllegalArgumentException> { FitToBoundsTextAutoSize(7.sp, 12.sp, 0.sp) }
        assertFailsWith<IllegalArgumentException> { FitToBoundsTextAutoSize(7.sp, 1.em, 0.5.sp) }
    }
}
