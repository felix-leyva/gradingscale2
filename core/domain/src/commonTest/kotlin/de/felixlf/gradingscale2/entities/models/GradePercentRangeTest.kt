package de.felixlf.gradingscale2.entities.models

import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GradePercentRangeTest {
    /** Stored in no order; the lowest grade starts above 0. */
    private val scale = scaleOf("C" to 0.5, "A" to 0.85, "D" to 0.2, "B" to 0.625)

    @Test
    fun `the best grade ends at 100 percent`() {
        assertEquals(GradePercentRange("A", 0.85, 1.0), scale.percentRangeAt(1.0, decimals = 2))
        assertEquals(GradePercentRange("A", 0.85, 1.0), scale.percentRangeAt(0.9, decimals = 2))
    }

    @Test
    fun `a middle grade ends one hundredth below the next better one`() {
        assertEquals(GradePercentRange("B", 0.625, 0.8499), scale.percentRangeAt(0.7, decimals = 2))
        assertEquals(GradePercentRange("C", 0.5, 0.6249), scale.percentRangeAt(0.6, decimals = 2))
    }

    @Test
    fun `it is the range of the grade that the percentage gets at a threshold`() {
        val best = GradePercentRange("A", 0.85, 1.0)
        assertEquals(best, scale.percentRangeAt(0.85, decimals = 2))
        assertEquals(best, scale.percentRangeAt(0.85 - 1e-10, decimals = 2))
        assertEquals("B", scale.percentRangeAt(0.8499, decimals = 2)?.gradeName)
    }

    @Test
    fun `the lowest grade starts at 0 although its threshold is higher`() {
        val lowest = GradePercentRange("D", 0.0, 0.4999)
        assertEquals(lowest, scale.percentRangeAt(0.3, decimals = 2))
        assertEquals(lowest, scale.percentRangeAt(0.1, decimals = 2))
        assertEquals(lowest, scale.percentRangeAt(0.0, decimals = 2))
    }

    @Test
    fun `thresholds that are no whole hundredths`() {
        val thirds = scaleOf("A" to 2.0 / 3.0, "B" to 0.29, "C" to 0.0)

        assertEquals(GradePercentRange("B", 0.29, 0.6666), thirds.percentRangeAt(0.5, decimals = 2))
        assertEquals(GradePercentRange("C", 0.0, 0.2899), thirds.percentRangeAt(0.1, decimals = 2))
    }

    @Test
    fun `the range never ends before it starts`() {
        val close = scaleOf("A" to 0.50008, "B" to 0.50005, "C" to 0.0)

        assertEquals(GradePercentRange("B", 0.50005, 0.50007), close.percentRangeAt(0.50006, decimals = 2))
        // The largest shown value still counts as reaching the threshold, but lies a hair below it.
        val hair = scaleOf("A" to 0.92, "B" to 0.9199999905, "C" to 0.0)
        assertEquals(GradePercentRange("B", 0.9199999905, 0.9199999905), hair.percentRangeAt(0.9199999905, decimals = 2))
        // No value with six decimals lies in it.
        val tooNarrow = scaleOf("A" to 0.92, "B" to 0.919999995, "C" to 0.0)
        assertEquals(GradePercentRange("B", 0.919999995, 0.919999995), tooNarrow.percentRangeAt(0.919999995, decimals = 2))
    }

    @Test
    fun `the end has the decimals it is asked for`() {
        val whole = scaleOf("2" to 0.81, "1" to 0.92, "3" to 0.0)

        assertEquals(listOf(0.91, 0.919, 0.9199), (0..2).map { whole.percentRangeAt(0.85, it)?.end })
        assertEquals(listOf(0.8, 0.809, 0.8099), (0..2).map { whole.percentRangeAt(0.5, it)?.end })
        assertEquals(listOf(0.81, 0.81, 0.81), (0..2).map { whole.percentRangeAt(0.85, it)?.start })
    }

    @Test
    fun `a grade narrower than a step ends with more decimals`() {
        val narrow = scaleOf("1" to 0.92, "2" to 0.91995, "3" to 0.5, "4" to 0.0)

        (0..2).forEach { assertEquals(GradePercentRange("2", 0.91995, 0.91999), narrow.percentRangeAt(0.91997, it)) }
    }

    @Test
    fun `of two grades with one threshold the first counts and the last gets what is below`() {
        val twins = scaleOf("A" to 0.8, "B" to 0.4, "C" to 0.4)

        assertEquals(GradePercentRange("B", 0.4, 0.7999), twins.percentRangeAt(0.6, decimals = 2))
        assertEquals(GradePercentRange("C", 0.0, 0.3999), twins.percentRangeAt(0.2, decimals = 2))
    }

    @Test
    fun `grades with the same name keep their own ranges`() {
        val sameName = scaleOf("Pass" to 0.8, "Pass" to 0.4, "Fail" to 0.0)

        assertEquals(GradePercentRange("Pass", 0.8, 1.0), sameName.percentRangeAt(0.9, decimals = 2))
        assertEquals(GradePercentRange("Pass", 0.4, 0.7999), sameName.percentRangeAt(0.5, decimals = 2))
    }

    @Test
    fun `one grade covers everything and no grade nothing`() {
        assertEquals(GradePercentRange("Only", 0.0, 1.0), scaleOf("Only" to 0.6).percentRangeAt(0.7, decimals = 2))
        assertNull(scaleOf().percentRangeAt(0.7, decimals = 2))
    }

    private fun scaleOf(vararg grades: Pair<String, Double>) = GradeScale(
        id = "s",
        gradeScaleName = "Scale",
        totalPoints = 100.0,
        grades = grades.mapIndexed { index, (name, percentage) ->
            Grade(namedGrade = name, percentage = percentage, idOfGradeScale = "s", nameOfScale = "Scale", uuid = "g$index")
        }.toPersistentList(),
    )
}
