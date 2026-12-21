package de.felixlf.gradingscale2.daosimpl

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.store.RubricStoreData
import de.felixlf.gradingscale2.store.StoredEvaluation
import de.felixlf.gradingscale2.store.StoredRosterEntry
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RubricStoreMutationsTest {

    private fun rubric(
        id: String,
        prefix: String = "",
    ) = Rubric(
        id = id,
        name = "Rubric $id",
        gradeScaleId = "de-1-6",
        criteria = persistentListOf(
            Criterion("${prefix}c-exec", "Execution", 0.4),
            Criterion(
                id = "${prefix}c-vocab",
                name = "Vocabulary",
                weight = 0.6,
                subCriteria = persistentListOf(Criterion("${prefix}c-range", "Range", 0.5), Criterion("${prefix}c-choice", "Choice", 0.5)),
            ),
        ),
    )

    private val distractor = rubric("r-dist", prefix = "dist-")
    private val target = rubric("r-1")
    private val seeded = RubricStoreData(
        rubrics = persistentListOf(distractor, target),
        evaluations = persistentListOf(
            StoredEvaluation("ev-dist", distractor.id, "Dist", classId = "class-1", roster = persistentListOf(StoredRosterEntry("st-1"))),
            StoredEvaluation("ev-1", target.id, "Exam", classId = "class-1", roster = persistentListOf(StoredRosterEntry("st-1"))),
        ),
        criterionGrades = persistentListOf(
            CriterionGrade("ev-dist", "st-1", "dist-c-exec", "1"),
            CriterionGrade("ev-1", "st-1", "c-exec", "1"),
            CriterionGrade("ev-1", "st-1", "c-range", "2"),
            CriterionGrade("ev-1", "st-1", "c-choice", "3"),
        ),
    )

    @Test
    fun upsert_appends_new_rubric_and_canonicalizes_its_descriptors() {
        val incoming = rubric("r-new", prefix = "new-").copy(
            descriptors = persistentListOf(
                Descriptor("wrong-rubric", "new-c-range", "2", "Second"),
                Descriptor("r-new", "new-c-vocab", "1", "Parent is not a leaf"),
                Descriptor("r-new", "new-c-exec", "1", "First"),
                Descriptor("r-new", "new-c-exec", "1", "First, last wins"),
            ),
        )

        val updated = assertNotNull(RubricStoreMutations.upsertRubric(seeded, incoming).getOrNull())

        assertEquals(listOf("r-dist", "r-1", "r-new"), updated.rubrics.map { it.id })
        assertEquals(
            listOf(
                Descriptor("r-new", "new-c-exec", "1", "First, last wins"),
                Descriptor("r-new", "new-c-range", "2", "Second"),
            ),
            updated.rubrics.last().descriptors,
        )
        assertEquals(seeded.criterionGrades, updated.criterionGrades)
    }

    @Test
    fun upsert_replaces_in_place_and_prunes_grades_of_removed_or_newly_parented_criteria_only() {
        val reshaped = target.copy(
            name = "Renamed",
            criteria = persistentListOf(
                Criterion("c-exec", "Execution", 0.4, persistentListOf(Criterion("c-fluency", "Fluency", 1.0))),
                Criterion("c-vocab", "Vocabulary", 0.6, persistentListOf(Criterion("c-range", "Range", 1.0))),
            ),
        )

        val updated = assertNotNull(RubricStoreMutations.upsertRubric(seeded, reshaped).getOrNull())

        assertEquals(listOf("r-dist", "r-1"), updated.rubrics.map { it.id })
        assertEquals("Renamed", updated.rubrics[1].name)
        assertEquals(
            listOf(CriterionGrade("ev-dist", "st-1", "dist-c-exec", "1"), CriterionGrade("ev-1", "st-1", "c-range", "2")),
            updated.criterionGrades,
        )
    }

    @Test
    fun upsert_rejects_invalid_structure_and_criterion_ids_owned_by_another_rubric() {
        val duplicateIds = target.copy(criteria = persistentListOf(Criterion("c-1", "A", 0.5), Criterion("c-1", "B", 0.5)))
        val stealing = rubric("r-thief").copy(criteria = persistentListOf(Criterion("dist-c-range", "Stolen", 1.0)))

        assertTrue(RubricStoreMutations.upsertRubric(seeded, duplicateIds).isNone())
        assertTrue(RubricStoreMutations.upsertRubric(seeded, stealing).isNone())
        // Re-saving a rubric with its own IDs is not a collision.
        assertTrue(RubricStoreMutations.upsertRubric(seeded, target).isSome())
    }

    @Test
    fun delete_cascades_evaluations_and_grades_of_target_and_keeps_distractor() {
        val updated = assertNotNull(RubricStoreMutations.deleteRubric(seeded, target.id).getOrNull())

        assertEquals(listOf(distractor), updated.rubrics)
        assertEquals(listOf("ev-dist"), updated.evaluations.map { it.id })
        assertEquals(listOf(CriterionGrade("ev-dist", "st-1", "dist-c-exec", "1")), updated.criterionGrades)
    }

    @Test
    fun delete_keeps_classes_and_students() {
        val withClasses = seeded.copy(
            students = persistentListOf(Student("st-1", "Lena")),
            classes = persistentListOf(SchoolClass("class-1", "9b", studentIds = persistentListOf("st-1"))),
        )

        val updated = assertNotNull(RubricStoreMutations.deleteRubric(withClasses, target.id).getOrNull())

        assertEquals(withClasses.students, updated.students)
        assertEquals(withClasses.classes, updated.classes)
    }

    @Test
    fun delete_returns_None_for_unknown_rubric() {
        assertTrue(RubricStoreMutations.deleteRubric(seeded, "missing").isNone())
        assertTrue(RubricStoreMutations.deleteRubric(RubricStoreData(), target.id).isNone())
    }
}
