package de.felixlf.gradingscale2.features.rubric.components.share

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareHitTester.ANGULAR_EPSILON
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareTestFixtures.allZero
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareTestFixtures.oralExam
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareTestFixtures.roundingShortOfOne
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareTestFixtures.tapAt
import kotlinx.collections.immutable.persistentListOf
import kotlin.math.nextDown
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GradeShareHitTesterTest {

    private val rings = GradeShareRings.forOuterRadius(100f)

    @Test
    fun ringsForOuterRadiusUsesFractions() {
        assertEquals(GradeShareRings(holeRadius = 50f, splitRadius = 76f, outerRadius = 100f), rings)
    }

    @Test
    fun circleFractionAtCardinalPoints() {
        assertEquals(0.0, GradeShareHitTester.circleFraction(dx = 0f, dy = -10f), TOLERANCE)
        assertEquals(0.25, GradeShareHitTester.circleFraction(dx = 10f, dy = 0f), TOLERANCE)
        assertEquals(0.5, GradeShareHitTester.circleFraction(dx = 0f, dy = 10f), TOLERANCE)
        assertEquals(0.75, GradeShareHitTester.circleFraction(dx = -10f, dy = 0f), TOLERANCE)

        val justLeftOfTwelve = GradeShareHitTester.circleFraction(dx = -0.01f, dy = -10f)
        assertTrue(justLeftOfTwelve > 0.999, "was $justLeftOfTwelve")
        assertTrue(justLeftOfTwelve < 1.0, "was $justLeftOfTwelve")
        assertEquals(0.0, GradeShareHitTester.circleFraction(dx = -Float.MIN_VALUE, dy = -10f))
    }

    @Test
    fun hitTestRadialBoundaries() {
        assertNull(hit(oralExam, dx = 0f, dy = -49.99f))
        assertEquals("vocab", hit(oralExam, dx = 0f, dy = -50f))
        assertEquals("vocab", hit(oralExam, dx = 0f, dy = -75.99f))
        assertEquals("range", hit(oralExam, dx = 0f, dy = -76f))
        assertEquals("range", hit(oralExam, dx = 0f, dy = -100f))
        assertNull(hit(oralExam, dx = 0f, dy = -100.01f))
        assertEquals("word-choice", hit(oralExam, dx = 76f, dy = 0f))
    }

    @Test
    fun hitTestAngularBoundariesUseClearMargins() {
        assertEquals("vocab", hitAt(oralExam, 0.30 - HALF_DEGREE, INNER))
        assertEquals("word-choice", hitAt(oralExam, 0.30 - HALF_DEGREE, OUTER))
        assertEquals("grammar", hitAt(oralExam, 0.30 + HALF_DEGREE, INNER))
        assertEquals("accents", hitAt(oralExam, 0.30 + HALF_DEGREE, OUTER))

        assertEquals("range", hitAt(oralExam, 0.18 - HALF_DEGREE, OUTER))
        assertEquals("word-choice", hitAt(oralExam, 0.18 + HALF_DEGREE, OUTER))

        // Accents + Conjugation accumulate to 0.6000000000000001, not 0.6.
        assertEquals("conjugation", hitAt(oralExam, 0.60 - HALF_DEGREE, OUTER))
        assertEquals("structure", hitAt(oralExam, 0.60 + HALF_DEGREE, OUTER))
        assertEquals("grammar", hitAt(oralExam, 0.60 + HALF_DEGREE, INNER))
    }

    @Test
    fun hitTestNeverReturnsZeroSweepSliceBeforeTarget() {
        val breakdown = GradeShareCalculator.breakdown(
            persistentListOf(
                Criterion(
                    id = "zero",
                    name = "Zero",
                    weight = 0.0,
                    subCriteria = persistentListOf(
                        Criterion(id = "zero-sub", name = "Zero sub", weight = 1.0),
                    ),
                ),
                Criterion(id = "a", name = "A", weight = 0.4),
                Criterion(id = "b", name = "B", weight = 0.6),
            ),
        )

        assertEquals("a", hitAt(breakdown, 0.0, INNER))
        assertEquals("a", hitAt(breakdown, 0.0, OUTER))
        assertEquals("b", hitAt(breakdown, 0.5, OUTER))
    }

    @Test
    fun hitTestBeyondLastEndBelongsToLastWeightedSlice() {
        assertTrue(roundingShortOfOne.mains[2].endOfTotal < 1.0, "fixture must end short of 1.0")
        assertTrue(roundingShortOfOne.subs.last().endOfTotal < 1.0, "fixture subs must end short of 1.0")

        val almostFullTurn = 359.9 / 360.0
        assertEquals("c", hitAt(roundingShortOfOne, almostFullTurn, INNER))
        assertEquals("c2", hitAt(roundingShortOfOne, almostFullTurn, OUTER))
    }

    @Test
    fun sliceIdAtCoversTheSliverBeforeTwelveOClock() {
        val mains = roundingShortOfOne.mains
        val lastEnd = mains[2].endOfTotal
        // Past the last slice's own [offset - ε, end - ε) span, so only the "last weighted slice" rule can claim it.
        val pastLastSpan = 1.0 - 1e-12
        assertTrue(pastLastSpan >= lastEnd - ANGULAR_EPSILON)
        // 0.9999999999999999 is the largest Double below 1.0, i.e. the end of the running sum itself.
        assertEquals(1.0.nextDown(), lastEnd)

        assertEquals("c", GradeShareHitTester.sliceIdAt(mains, pastLastSpan))
        assertEquals("c2", GradeShareHitTester.sliceIdAt(roundingShortOfOne.subs, pastLastSpan))
        assertEquals("c", GradeShareHitTester.sliceIdAt(mains, lastEnd))
        assertEquals("c", GradeShareHitTester.sliceIdAt(mains, lastEnd - ANGULAR_EPSILON / 2))
        assertEquals("c", GradeShareHitTester.sliceIdAt(mains, lastEnd - 2 * ANGULAR_EPSILON))
    }

    @Test
    fun sliceIdAtBoundaryUsesEpsilonTolerance() {
        val mains = roundingShortOfOne.mains
        val boundary = mains[0].endOfTotal

        assertEquals("a", GradeShareHitTester.sliceIdAt(mains, boundary - 2 * ANGULAR_EPSILON))
        assertEquals("b", GradeShareHitTester.sliceIdAt(mains, boundary - ANGULAR_EPSILON / 2))
        assertEquals("b", GradeShareHitTester.sliceIdAt(mains, boundary))
        assertEquals("b", GradeShareHitTester.sliceIdAt(mains, boundary + ANGULAR_EPSILON))
        assertEquals("a", GradeShareHitTester.sliceIdAt(mains, 0.0))
    }

    @Test
    fun sliceIdAtReturnsNullBeforeFirstSliceOfASubset() {
        val grammarSubs = oralExam.subsOf("grammar")

        assertNull(GradeShareHitTester.sliceIdAt(grammarSubs, 0.10))
        assertNull(GradeShareHitTester.sliceIdAt(grammarSubs, 0.30 - 2 * ANGULAR_EPSILON))
        assertEquals("accents", GradeShareHitTester.sliceIdAt(grammarSubs, 0.30))
        assertEquals("structure", GradeShareHitTester.sliceIdAt(grammarSubs, 0.95))
    }

    @Test
    fun hitTestGradedDirectlyMainOwnsOuterRing() {
        assertEquals("execution", hitAt(oralExam, 0.85, OUTER))
        assertEquals("execution", hitAt(oralExam, 0.85, INNER))
        assertEquals("conjugation", hitAt(oralExam, 0.50, OUTER))
        assertEquals("grammar", hitAt(oralExam, 0.50, INNER))
    }

    @Test
    fun hitTestWithoutWeightedSlicesReturnsNull() {
        assertNull(hitAt(GradeShareBreakdown.Empty, 0.25, INNER))
        assertNull(hitAt(allZero, 0.25, INNER))
        assertNull(hitAt(allZero, 0.0, OUTER))
        assertNull(GradeShareHitTester.sliceIdAt(allZero.orderedShares, 0.0))
    }

    private fun hit(breakdown: GradeShareBreakdown, dx: Float, dy: Float): String? =
        GradeShareHitTester.hitTest(breakdown, rings, dx, dy)

    private fun hitAt(breakdown: GradeShareBreakdown, fraction: Double, radius: Float): String? {
        val tap = tapAt(fraction, radius)
        return hit(breakdown, tap.dx, tap.dy)
    }

    private companion object {
        const val TOLERANCE = 1e-9
        const val HALF_DEGREE = 0.5 / 360.0
        const val INNER = 60f
        const val OUTER = 90f
    }
}
