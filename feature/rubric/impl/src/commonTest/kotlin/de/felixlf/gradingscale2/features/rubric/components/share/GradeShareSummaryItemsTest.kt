package de.felixlf.gradingscale2.features.rubric.components.share

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareTestFixtures.oralExam
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GradeShareSummaryItemsTest {

    @Test
    fun summaryItemsFollowLegendOrder() {
        val items = gradeShareSummaryItems(oralExam)

        assertEquals(
            listOf("Vocabulary", "Range", "Word choice", "Grammar", "Accents", "Conjugation", "Sentence structure", "Execution"),
            items.map { it.name },
        )
        assertEquals(oralExam.orderedShares.map { it.shareOfTotal }, items.map { it.shareOfTotal })
        assertEquals(oralExam.orderedShares.map { GradeShareNote.from(it) }, items.map { it.note })
        assertEquals(GradeShareNote.OfParent(localWeight = 0.6, parentName = "Vocabulary"), items[1].note)
        assertTrue(items.none { it.isNameMissing })
    }

    @Test
    fun summaryItemsFlagBlankNames() {
        val breakdown = GradeShareCalculator.breakdown(
            persistentListOf(
                Criterion(
                    id = "named",
                    name = "Named",
                    weight = 0.5,
                    subCriteria = persistentListOf(
                        Criterion(id = "named-sub", name = "Named sub", weight = 0.5),
                        Criterion(id = "blank-sub", name = "", weight = 0.5),
                    ),
                ),
                Criterion(id = "whitespace", name = "   ", weight = 0.5),
            ),
        )

        assertEquals(listOf(false, false, true, true), gradeShareSummaryItems(breakdown).map { it.isNameMissing })
    }

    @Test
    fun emptyBreakdownHasNoItems() {
        assertTrue(gradeShareSummaryItems(GradeShareBreakdown.Empty).isEmpty())
    }
}
