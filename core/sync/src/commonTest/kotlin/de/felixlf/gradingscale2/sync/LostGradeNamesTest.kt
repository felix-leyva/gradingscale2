package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class LostGradeNamesTest {
    private val rubric = Rubric(
        id = "r1",
        name = "Essay",
        gradeScaleId = "g1",
        criteria = persistentListOf(
            Criterion("c1", "Content", 0.5, persistentListOf(Criterion("c1a", "Facts", 0.5), Criterion("c1b", "Order", 0.5))),
            Criterion("c2", "Style", 0.5),
        ),
    )
    private val scale = GradeScale(
        "g1",
        "Scale",
        10.0,
        persistentListOf(Grade("2", 0.0, "g1", "Scale", "g1b"), Grade("1", 0.6, "g1", "Scale", "g1a")),
    )

    private fun name(rubric: Rubric?, scale: GradeScale?, criterionId: String = "c2", levelKey: String = "g1a", exact: Double? = null) =
        LostGradeNames(rubric, scale)
            .nameGrade(SyncItem.CriterionGrade("e1", "s1", criterionId, levelKey, exact), "r1", "Exam", "Ada")
            .run { listOf(grade.criterionId, rubricId, rubricName, evaluationName, studentName, criterionName, levelName, percent) }

    @Test
    fun a_grade_on_a_scale_has_all_names() {
        assertEquals(listOf("c1b", "r1", "Essay", "Exam", "Ada", "Order", "1", 0.8), name(rubric, scale, criterionId = "c1b"))
        assertEquals(listOf("c2", "r1", "Essay", "Exam", "Ada", "Style", "2", 0.295), name(rubric, scale, levelKey = "g1b"))
    }

    @Test
    fun an_exact_percentage_goes_before_the_level_and_needs_none() {
        assertEquals(listOf("1", 0.61), name(rubric, scale, exact = 0.61).takeLast(2))
        assertEquals(listOf(null, 0.61), name(rubric, scale, levelKey = "gone", exact = 0.61).takeLast(2))
        assertEquals(listOf("1", null), name(rubric, scale, exact = 1.01).takeLast(2), "a damaged one is no percentage")
    }

    @Test
    fun own_levels_are_used_and_not_the_scale() {
        val levels = persistentListOf(CustomLevel("l1", "Good", 0.5), CustomLevel("l2", "Basic", 0.0))
        val custom = rubric.copy(levelMode = LevelMode.Custom(levels))
        assertEquals(listOf("Good", 0.75), name(custom, scale, levelKey = "l1").takeLast(2))
        assertEquals(listOf(null, null), name(custom, scale, levelKey = "g1a").takeLast(2))
    }

    @Test
    fun the_copy_of_a_deleted_scale_is_used_where_the_scale_has_no_answer() {
        val copies = persistentListOf(CustomLevel("g0a", "Before", 0.8), CustomLevel("g1a", "Copied", 0.4), CustomLevel("g2a", "Low", 0.01))
        val copied = rubric.copy(deletedScaleLevels = copies)
        assertEquals(listOf("Copied", 0.595), name(copied, scale = null).takeLast(2))
        assertEquals(listOf("1", 0.8), name(copied, scale).takeLast(2))
        assertEquals(listOf("Before", 0.9), name(copied, scale, levelKey = "g0a").takeLast(2))
    }

    @Test
    fun the_written_text_of_the_criterion_and_level_is_kept_and_no_other() {
        val descriptors = persistentListOf(
            Descriptor("r1", "c1a", "g1a", "Other criterion"),
            Descriptor("r1", "c2", "g1b", "Other level"),
            Descriptor("r1", "c2", "g1a", "Clear and lively"),
            Descriptor("r1", "c1b", "g1a", "  "),
        )
        val written = rubric.copy(descriptors = descriptors)

        fun textOf(criterionId: String, levelKey: String) = LostGradeNames(written, scale)
            .nameGrade(SyncItem.CriterionGrade("e1", "s1", criterionId, levelKey), "r1", "Exam", "Ada")
            .levelText

        assertEquals("Clear and lively", textOf("c2", "g1a"))
        assertEquals(null, textOf("c1b", "g1a"), "a blank one is none")
        assertEquals(null, textOf("c1b", "g1b"), "never the level name")
        assertEquals(null, LostGradeNames(null, scale).nameGrade(SyncItem.CriterionGrade("e1", "s1", "c2", "g1a"), "r1", "", "").levelText)
    }

    @Test
    fun an_unknown_criterion_and_a_damaged_rubric_leave_names_open() {
        assertEquals(listOf("c9", "r1", "Essay", "Exam", "Ada", null, "1", 0.8), name(rubric, scale, criterionId = "c9"))
        assertEquals(listOf("c2", "r1", null, "Exam", "Ada", null, null, 0.3), name(null, null, exact = 0.3))
    }
}
