package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals

class FitToBoundsTextAutoSizeTest {
    @Test
    fun sizesGoFromTheLargestToTheSmallestInHalfSteps() =
        assertEquals(listOf(9.dp, 8.5.dp, 8.dp, 7.5.dp, 7.dp), sizes(min = 7.dp, max = 9f))

    @Test
    fun theSmallestSizeIsTheLastOneAlsoWhenTheStepsDoNotMeetIt() =
        assertEquals(listOf(8.dp, 7.5.dp, 7.2.dp), sizes(min = 7.2.dp, max = 8f))

    @Test
    fun equalSmallestAndLargestGiveOneSize() = assertEquals(listOf(12.dp), sizes(min = 12.dp, max = 12f))

    @Test
    fun onlyTheLargestSizeGrowsWithTheFontScale() =
        assertEquals(listOf(10.dp, 9.5.dp, 9.dp, 8.5.dp, 8.dp), sizes(min = 8.dp, max = 8f, fontScale = 1.25f))

    @Test
    fun theLargestSizeStopsGrowingAtTheMaximumFontScale() =
        assertEquals(sizes(min = 7.dp, max = 8f, fontScale = 1.5f), sizes(min = 7.dp, max = 8f, fontScale = 2f))

    private fun sizes(min: Dp, max: Float, fontScale: Float = 1f): List<Dp> =
        FitToBoundsTextAutoSize(minSize = min, maxFontSize = max.sp, maxFontScale = 1.5f)
            .candidateSizes(Density(density = 2f, fontScale = fontScale))
}
