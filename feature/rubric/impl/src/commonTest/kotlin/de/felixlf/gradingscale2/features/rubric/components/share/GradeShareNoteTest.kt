package de.felixlf.gradingscale2.features.rubric.components.share

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareTestFixtures.oralExam
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class GradeShareNoteTest {

    @Test
    fun noteForEachShareKind() {
        assertEquals(GradeShareNote.SubCriteriaCount(2), GradeShareNote.from(oralExam.mains[0]))
        assertEquals(GradeShareNote.SubCriteriaCount(3), GradeShareNote.from(oralExam.mains[1]))
        assertEquals(GradeShareNote.GradedDirectly, GradeShareNote.from(oralExam.mains[2]))
        assertEquals(GradeShareNote.OfParent(localWeight = 0.6, parentName = "Vocabulary"), GradeShareNote.from(oralExam.subs[0]))
        assertEquals(GradeShareNote.OfParent(localWeight = 0.5, parentName = "Grammar"), GradeShareNote.from(oralExam.subs[3]))
    }

    @Test
    fun mainWithSingleSubCountsOne() {
        val breakdown = GradeShareCalculator.breakdown(
            persistentListOf(
                Criterion(
                    id = "solo",
                    name = "Solo",
                    weight = 1.0,
                    subCriteria = persistentListOf(Criterion(id = "only", name = "Only", weight = 1.0)),
                ),
            ),
        )

        assertEquals(GradeShareNote.SubCriteriaCount(1), GradeShareNote.from(breakdown.mains.single()))
    }
}
