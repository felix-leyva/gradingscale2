package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GradeShareCalculatorTest {

    @Test
    fun breakdownOfOralExamHasExactSharesOffsetsAndIndices() {
        val breakdown = GradeShareCalculator.breakdown(oralExamCriteria())

        assertEquals(3, breakdown.mains.size)
        assertMain(breakdown.mains[0], id = "vocab", name = "Vocabulary", index = 0, weight = 0.3, share = 0.30, offset = 0.0, subCount = 2)
        assertMain(breakdown.mains[1], id = "grammar", name = "Grammar", index = 1, weight = 0.4, share = 0.40, offset = 0.30, subCount = 3)
        assertMain(
            breakdown.mains[2],
            id = "execution",
            name = "Execution",
            index = 2,
            weight = 0.3,
            share = 0.30,
            offset = 0.70,
            subCount = 0,
        )
        assertFalse(breakdown.mains[0].isGradedDirectly)
        assertFalse(breakdown.mains[1].isGradedDirectly)
        assertTrue(breakdown.mains[2].isGradedDirectly)
        assertEquals(1.0, breakdown.mains[2].endOfTotal, TOLERANCE)

        assertEquals(5, breakdown.subs.size)
        assertSub(breakdown.subs[0], id = "range", name = "Range", weight = 0.6, share = 0.18, offset = 0.0, subIndex = 0)
        assertParent(breakdown.subs[0], mainIndex = 0, subCount = 2, parentId = "vocab", parentName = "Vocabulary")
        assertSub(breakdown.subs[1], id = "word-choice", name = "Word choice", weight = 0.4, share = 0.12, offset = 0.18, subIndex = 1)
        assertParent(breakdown.subs[1], mainIndex = 0, subCount = 2, parentId = "vocab", parentName = "Vocabulary")
        assertSub(breakdown.subs[2], id = "accents", name = "Accents", weight = 0.25, share = 0.10, offset = 0.30, subIndex = 0)
        assertParent(breakdown.subs[2], mainIndex = 1, subCount = 3, parentId = "grammar", parentName = "Grammar")
        assertSub(breakdown.subs[3], id = "conjugation", name = "Conjugation", weight = 0.5, share = 0.20, offset = 0.40, subIndex = 1)
        assertParent(breakdown.subs[3], mainIndex = 1, subCount = 3, parentId = "grammar", parentName = "Grammar")
        assertSub(
            breakdown.subs[4],
            id = "structure",
            name = "Sentence structure",
            weight = 0.25,
            share = 0.10,
            offset = 0.60,
            subIndex = 2,
        )
        assertParent(breakdown.subs[4], mainIndex = 1, subCount = 3, parentId = "grammar", parentName = "Grammar")

        assertEquals(RubricCalculator.effectiveWeight(0.3, 0.6), breakdown.subs[0].shareOfTotal, TOLERANCE)
        assertEquals(RubricCalculator.effectiveWeight(0.4, 0.5), breakdown.subs[3].shareOfTotal, TOLERANCE)
    }

    @Test
    fun emptyTreeReturnsEmpty() {
        assertEquals(GradeShareBreakdown.Empty, GradeShareCalculator.breakdown(persistentListOf()))
    }

    @Test
    fun allZeroMainWeightsListEveryRowAtZero() {
        val breakdown = GradeShareCalculator.breakdown(
            persistentListOf(
                Criterion(id = "a", name = "A", weight = 0.0),
                Criterion(
                    id = "b",
                    name = "B",
                    weight = 0.0,
                    subCriteria = persistentListOf(
                        Criterion(id = "b1", name = "B1", weight = 0.6),
                        Criterion(id = "b2", name = "B2", weight = 0.4),
                    ),
                ),
            ),
        )

        assertEquals(listOf("a", "b", "b1", "b2"), breakdown.orderedShares.map { it.id })
        breakdown.orderedShares.forEach { share ->
            assertEquals(0.0, share.shareOfTotal, "share of ${share.id}")
            assertEquals(0.0, share.offsetOfTotal, "offset of ${share.id}")
            assertEquals(0.0, share.endOfTotal, "end of ${share.id}")
        }
        assertEquals(listOf(0.6, 0.4), breakdown.subs.map { it.localWeight })
    }

    @Test
    fun mainWeightTotalOfOneGivesThatMainTheWholeCircle() {
        val breakdown = GradeShareCalculator.breakdown(
            persistentListOf(
                Criterion(id = "zero-first", name = "Zero first", weight = 0.0),
                Criterion(id = "one", name = "One", weight = 1.0),
                Criterion(id = "zero-last", name = "Zero last", weight = 0.0),
            ),
        )

        assertEquals(listOf(0.0, 1.0, 0.0), breakdown.mains.map { it.shareOfTotal })
        assertEquals(listOf(0.0, 0.0, 1.0), breakdown.mains.map { it.offsetOfTotal })
        assertEquals(listOf(0.0, 1.0, 1.0), breakdown.mains.map { it.endOfTotal })
    }

    @Test
    fun unbalancedMainsAreNormalisedByActualTotal() {
        val under = GradeShareCalculator.breakdown(
            persistentListOf(
                Criterion(id = "a", name = "A", weight = 0.5),
                Criterion(
                    id = "b",
                    name = "B",
                    weight = 0.3,
                    subCriteria = persistentListOf(
                        Criterion(id = "b1", name = "B1", weight = 0.5),
                        Criterion(id = "b2", name = "B2", weight = 0.5),
                    ),
                ),
            ),
        )
        assertEquals(0.625, under.mains[0].shareOfTotal, TOLERANCE)
        assertEquals(0.375, under.mains[1].shareOfTotal, TOLERANCE)
        assertEquals(0.625, under.mains[1].offsetOfTotal, TOLERANCE)
        assertEquals(1.0, under.mains.last().endOfTotal, TOLERANCE)
        assertEquals(0.1875, under.subs[0].shareOfTotal, TOLERANCE)
        assertEquals(0.8125, under.subs[1].offsetOfTotal, TOLERANCE)
        assertEquals(1.0, under.subs.last().endOfTotal, TOLERANCE)

        val over = GradeShareCalculator.breakdown(
            persistentListOf(
                Criterion(id = "a", name = "A", weight = 0.7),
                Criterion(id = "b", name = "B", weight = 0.5),
            ),
        )
        assertEquals(70.0 / 120.0, over.mains[0].shareOfTotal, TOLERANCE)
        assertEquals(50.0 / 120.0, over.mains[1].shareOfTotal, TOLERANCE)
        assertEquals(1.0, over.mains.sumOf { it.shareOfTotal }, TOLERANCE)
        assertEquals(1.0, over.mains.last().endOfTotal, TOLERANCE)
    }

    @Test
    fun zeroWeightMainInMiddleKeepsOffsetsContiguous() {
        val breakdown = GradeShareCalculator.breakdown(
            persistentListOf(
                Criterion(id = "a", name = "A", weight = 0.4),
                Criterion(
                    id = "zero",
                    name = "Zero",
                    weight = 0.0,
                    subCriteria = persistentListOf(
                        Criterion(id = "z1", name = "Z1", weight = 0.7),
                        Criterion(id = "z2", name = "Z2", weight = 0.3),
                    ),
                ),
                Criterion(id = "c", name = "C", weight = 0.6),
            ),
        )

        val zero = breakdown.mains[1]
        assertEquals(0.0, zero.shareOfTotal)
        assertEquals(0.40, zero.offsetOfTotal, TOLERANCE)
        assertEquals(breakdown.mains[0].endOfTotal, zero.offsetOfTotal)
        assertEquals(zero.endOfTotal, breakdown.mains[2].offsetOfTotal)
        breakdown.subsOf("zero").forEach { sub ->
            assertEquals(0.0, sub.shareOfTotal)
            assertEquals(0.40, sub.offsetOfTotal, TOLERANCE)
        }
    }

    @Test
    fun subOffsetsStartAtParentOffset() {
        val breakdown = GradeShareCalculator.breakdown(oralExamCriteria())
        val grammar = breakdown.mains[1]
        val grammarSubs = breakdown.subsOf("grammar")

        assertEquals(grammar.offsetOfTotal, grammarSubs.first().offsetOfTotal)
        grammarSubs.zipWithNext().forEach { (previous, next) ->
            assertEquals(previous.endOfTotal, next.offsetOfTotal)
        }
        assertEquals(grammar.endOfTotal, grammarSubs.last().endOfTotal, TOLERANCE)
        assertEquals(grammar.shareOfTotal, grammarSubs.sumOf { it.shareOfTotal }, TOLERANCE)
    }

    private fun assertMain(
        main: CriterionShare.Main,
        id: String,
        name: String,
        index: Int,
        weight: Double,
        share: Double,
        offset: Double,
        subCount: Int,
    ) {
        assertEquals(id, main.id)
        assertEquals(name, main.name)
        assertEquals(index, main.mainIndex)
        assertEquals(weight, main.localWeight)
        assertEquals(share, main.shareOfTotal, TOLERANCE)
        assertEquals(offset, main.offsetOfTotal, TOLERANCE)
        assertEquals(offset + share, main.endOfTotal, TOLERANCE)
        assertEquals(subCount, main.subCount)
    }

    private fun assertSub(
        sub: CriterionShare.Sub,
        id: String,
        name: String,
        weight: Double,
        share: Double,
        offset: Double,
        subIndex: Int,
    ) {
        assertEquals(id, sub.id)
        assertEquals(name, sub.name)
        assertEquals(weight, sub.localWeight)
        assertEquals(share, sub.shareOfTotal, TOLERANCE)
        assertEquals(offset, sub.offsetOfTotal, TOLERANCE)
        assertEquals(offset + share, sub.endOfTotal, TOLERANCE)
        assertEquals(subIndex, sub.subIndex)
    }

    private fun assertParent(
        sub: CriterionShare.Sub,
        mainIndex: Int,
        subCount: Int,
        parentId: String,
        parentName: String,
    ) {
        assertEquals(mainIndex, sub.mainIndex)
        assertEquals(subCount, sub.subCount)
        assertEquals(parentId, sub.parentId)
        assertEquals(parentName, sub.parentName)
    }

    private companion object {
        const val TOLERANCE = 1e-9

        fun oralExamCriteria() = persistentListOf(
            Criterion(
                id = "vocab",
                name = "Vocabulary",
                weight = 0.3,
                subCriteria = persistentListOf(
                    Criterion(id = "range", name = "Range", weight = 0.6),
                    Criterion(id = "word-choice", name = "Word choice", weight = 0.4),
                ),
            ),
            Criterion(
                id = "grammar",
                name = "Grammar",
                weight = 0.4,
                subCriteria = persistentListOf(
                    Criterion(id = "accents", name = "Accents", weight = 0.25),
                    Criterion(id = "conjugation", name = "Conjugation", weight = 0.5),
                    Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
                ),
            ),
            Criterion(id = "execution", name = "Execution", weight = 0.3),
        )
    }
}
