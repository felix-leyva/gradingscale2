package de.felixlf.gradingscale2.daosimpl

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.store.RubricStoreData
import de.felixlf.gradingscale2.store.StoredEvaluation
import de.felixlf.gradingscale2.store.StoredRosterEntry
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CriterionGradeStoreMutationsTest {

    private val existingGrade = CriterionGrade("ev-1", "st-2", "c-leaf", "1", 0.5)
    private val seeded = RubricStoreData(
        rubrics = persistentListOf(
            Rubric("r-dist", "Dist", gradeScaleId = "de", criteria = persistentListOf(Criterion("d-leaf", "Leaf", 1.0))),
            Rubric(
                id = "r-1",
                name = "Target",
                gradeScaleId = "de",
                criteria = persistentListOf(
                    Criterion("c-leaf", "Leaf", 0.5),
                    Criterion("c-parent", "Parent", 0.5, persistentListOf(Criterion("c-sub", "Sub", 1.0))),
                ),
            ),
        ),
        evaluations = persistentListOf(
            StoredEvaluation("ev-dist", "r-dist", "Dist", classId = "class-1", roster = persistentListOf(StoredRosterEntry("st-1"))),
            StoredEvaluation(
                "ev-1",
                "r-1",
                "Exam",
                classId = "class-1",
                roster = persistentListOf(StoredRosterEntry("st-1"), StoredRosterEntry("st-2")),
            ),
        ),
        criterionGrades = persistentListOf(
            CriterionGrade("ev-1", "st-1", "c-leaf", "2"),
            existingGrade,
        ),
    )

    @Test
    fun upsert_appends_new_grade_on_leaf_and_sub_criteria() {
        val onSub = CriterionGrade("ev-1", "st-1", "c-sub", "3")

        val updated = assertNotNull(CriterionGradeStoreMutations.upsertGrade(seeded, onSub).getOrNull())

        assertEquals(seeded.criterionGrades + onSub, updated.criterionGrades)
    }

    @Test
    fun upsert_replaces_grade_with_same_key_in_place_after_distractor() {
        val replacement = existingGrade.copy(levelKey = "9", exactPercent = null)

        val updated = assertNotNull(CriterionGradeStoreMutations.upsertGrade(seeded, replacement).getOrNull())

        assertEquals(listOf(seeded.criterionGrades[0], replacement), updated.criterionGrades)
    }

    @Test
    fun upsert_rejects_dangling_evaluation_student_or_non_leaf_and_foreign_criteria() {
        listOf(
            CriterionGrade("missing", "st-1", "c-leaf", "1"),
            CriterionGrade("ev-1", "missing", "c-leaf", "1"),
            CriterionGrade("ev-1", "st-1", "c-parent", "1"),
            CriterionGrade("ev-1", "st-1", "d-leaf", "1"),
            CriterionGrade("ev-dist", "st-2", "d-leaf", "1"),
        ).forEach { invalid ->
            assertTrue(CriterionGradeStoreMutations.upsertGrade(seeded, invalid).isNone(), "grade=$invalid")
        }
    }

    @Test
    fun grades_accepted_for_leavers_rejected_for_non_roster() {
        val withLeaver = seeded.copy(
            evaluations = persistentListOf(
                StoredEvaluation(
                    id = "ev-1",
                    rubricId = "r-1",
                    name = "Exam",
                    classId = "class-1",
                    roster = persistentListOf(StoredRosterEntry("st-1"), StoredRosterEntry("st-left", leftClass = true)),
                ),
            ),
            classes = persistentListOf(SchoolClass("class-1", "9b", studentIds = persistentListOf("st-1", "st-new"))),
        )

        assertTrue(CriterionGradeStoreMutations.upsertGrade(withLeaver, CriterionGrade("ev-1", "st-left", "c-leaf", "1")).isSome())
        // A class member who is not on the roster (impossible through the DAOs, set up directly) is not gradable.
        assertTrue(CriterionGradeStoreMutations.upsertGrade(withLeaver, CriterionGrade("ev-1", "st-new", "c-leaf", "1")).isNone())
    }

    @Test
    fun upsert_rejects_evaluation_whose_rubric_is_missing() {
        val orphanEvaluation = seeded.copy(
            evaluations = persistentListOf(
                StoredEvaluation("ev-x", "gone", "Orphan", classId = "class-1", roster = persistentListOf(StoredRosterEntry("st-1"))),
            ),
        )
        assertTrue(CriterionGradeStoreMutations.upsertGrade(orphanEvaluation, CriterionGrade("ev-x", "st-1", "c-leaf", "1")).isNone())
    }

    @Test
    fun delete_matching_removes_only_matches_and_returns_same_instance_when_none_match() {
        val updated = CriterionGradeStoreMutations.deleteMatching(seeded) { it.studentId == "st-2" }
        assertEquals(listOf(seeded.criterionGrades[0]), updated.criterionGrades)

        assertSame(seeded, CriterionGradeStoreMutations.deleteMatching(seeded) { it.studentId == "missing" })
    }
}
