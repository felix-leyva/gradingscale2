package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals

class LostSubjectTest {
    private val grade = SyncItem.CriterionGrade("e1", "ada", "c1", "l1")
    private val evaluation = SyncItem.Evaluation("e1", "r1", "Exam", "k1", sortKey = 1)
    private val member = SyncItem.ClassMember("k1", "ada", position = 0)
    private val level = SyncItem.Grade("g1a", "1", 0.9, "g1", sortKey = 1)
    private val rubric = SyncItem.Rubric(
        Rubric(
            id = "r1",
            name = "Essay",
            gradeScaleId = "g1",
            levelMode = LevelMode.OnePerGrade,
            criteria = persistentListOf(Criterion("c1", "Style", 1.0)),
        ),
        sortKey = 1,
    )

    private val rubricKey = key(SyncCollectionType.Rubrics, "r1")
    private val evaluationKey = key(SyncCollectionType.Evaluations, "e1")
    private val pupilKey = key(SyncCollectionType.Students, "ada")
    private val classKey = key(SyncCollectionType.Classes, "k1")
    private val scaleKey = key(SyncCollectionType.GradeScales, "g1")
    private val rosterKey = key(SyncCollectionType.RosterRows, "e1", "ada")

    /** The same kinds, but not related to any of the lost rows. They stand before the others. */
    private val strangers = listOf(
        key(SyncCollectionType.Rubrics, "r0"),
        key(SyncCollectionType.Evaluations, "e0"),
        key(SyncCollectionType.Students, "ben"),
        key(SyncCollectionType.Classes, "k0"),
        key(SyncCollectionType.GradeScales, "g0"),
    )

    private fun key(collection: SyncCollectionType, vararg ids: String) = RowKey(collection, ids.toList().toImmutableList())

    private fun subjectOf(lost: SyncItem, cause: RowKey, vararg deleted: RowKey): RowKey =
        LostSubject.of(lost, deleted = (strangers + deleted).toSet(), cause = cause)

    @Test
    fun a_grade_goes_with_the_evaluation_then_the_pupil() {
        assertEquals(evaluationKey, subjectOf(grade, grade.key, grade.key, rosterKey, pupilKey, evaluationKey, rubricKey))
        assertEquals(pupilKey, subjectOf(grade, grade.key, grade.key, rosterKey, pupilKey))
    }

    @Test
    fun a_deleted_rubric_that_stays_explains_nothing() {
        assertEquals(pupilKey, subjectOf(grade, grade.key, rubricKey, grade.key, pupilKey))
        assertEquals(grade.key, subjectOf(grade, grade.key, rubricKey, grade.key))
    }

    @Test
    fun without_a_deleted_thing_the_row_that_takes_it_along_counts() {
        assertEquals(grade.key, subjectOf(grade, grade.key, grade.key))
        assertEquals(rosterKey, subjectOf(grade, rosterKey, rosterKey, grade.key))
    }

    @Test
    fun an_evaluation_names_itself_never_its_rubric_or_class() {
        assertEquals(evaluationKey, subjectOf(evaluation, evaluationKey, rubricKey, classKey, evaluationKey))
        assertEquals(evaluationKey, subjectOf(evaluation, evaluationKey, classKey, evaluationKey))
    }

    @Test
    fun a_member_goes_with_the_pupil_then_the_class() {
        assertEquals(pupilKey, subjectOf(member, member.key, member.key, classKey, pupilKey))
        assertEquals(classKey, subjectOf(member, member.key, member.key, classKey))
    }

    @Test
    fun a_level_goes_with_its_scale() {
        assertEquals(scaleKey, subjectOf(level, level.key, level.key, scaleKey))
        assertEquals(level.key, subjectOf(level, level.key, level.key))
    }

    /** It outlives its scale, so the scale explains nothing. */
    @Test
    fun a_rubric_names_itself() = assertEquals(rubricKey, subjectOf(rubric, rubricKey, scaleKey, rubricKey))
}
