package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import arrow.core.Option
import arrow.core.firstOrNone
import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.GradeScaleQueries
import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.SyncRowsQueries
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDbMapper
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem

/**
 * Rows are columns, not models: a value a model would refuse must be seen here, not look like a deleted row. Only
 * [gradeScale] gives a model.
 */
internal class SqlLocalRows(
    private val syncRowsQueries: SyncRowsQueries,
    private val rubricQueries: RubricQueries,
    private val classesQueries: ClassesQueries,
    private val rubricMapper: RubricDbMapper,
    private val gradeScaleQueries: GradeScaleQueries,
    private val gradeScaleMapper: JoinGradeScaleMapper,
) : LocalRows {
    override suspend fun read(key: RowKey): LocalRow {
        val ids = key.components
        return when (key.collection) {
            SyncCollectionType.GradeScales -> gradeScaleRow(id = ids[0]).orGone()
            SyncCollectionType.Grades -> grade(id = ids[0]).orGone()
            SyncCollectionType.Rubrics -> rubric(id = ids[0])
            SyncCollectionType.Classes -> schoolClass(id = ids[0]).orGone()
            SyncCollectionType.Students -> student(id = ids[0]).orGone()
            SyncCollectionType.ClassMembers -> classMember(classId = ids[0], studentId = ids[1]).orGone()
            SyncCollectionType.Evaluations -> evaluation(id = ids[0]).orGone()
            SyncCollectionType.RosterRows -> rosterRow(evaluationId = ids[0], studentId = ids[1]).orGone()
            SyncCollectionType.CriterionGrades ->
                criterionGrade(evaluationId = ids[0], studentId = ids[1], criterionId = ids[2]).orGone()
        }
    }

    override suspend fun gradeScale(id: String): Option<GradeScale> = gradeScaleMapper.mapToGradeScale(
        gradeScaleQueries.getGradeScaleWithGrades(id, gradeScaleMapper::mapToJoinedGradeScaleWithGradeDao).awaitAsList(),
    ).firstOrNone()

    private fun SyncItem?.orGone(): LocalRow = if (this == null) LocalRow.Gone else LocalRow.Present(this)

    private suspend fun gradeScaleRow(id: String): SyncItem? = syncRowsQueries.selectGradeScaleRow(id).awaitAsOneOrNull()?.let {
        SyncItem.GradeScale(it.id, it.grade_scale_name, it.total_points, it.sort_key, it.source_share_id)
    }

    private suspend fun grade(id: String): SyncItem? = syncRowsQueries.selectGradeRow(id).awaitAsOneOrNull()?.let {
        SyncItem.Grade(it.uuid, it.named_grade, it.percentage, it.scale_id, it.sort_key)
    }

    private suspend fun rubric(id: String): LocalRow {
        val row = rubricQueries.selectRubricById(id).awaitAsOneOrNull() ?: return LocalRow.Gone
        return rubricMapper.toRubric(
            rubric = row,
            criteria = rubricQueries.selectCriteriaByRubricId(id).awaitAsList(),
            customLevels = rubricQueries.selectCustomLevelsByRubricId(id).awaitAsList(),
            descriptors = rubricQueries.selectDescriptorsByRubricId(id).awaitAsList(),
        ).fold(
            ifEmpty = { LocalRow.Damaged },
            ifSome = { LocalRow.Present(SyncItem.Rubric(it, row.sort_key, row.source_share_id)) },
        )
    }

    private suspend fun schoolClass(id: String): SyncItem? = classesQueries.selectClassById(id).awaitAsOneOrNull()?.let {
        SyncItem.SchoolClass(it.id, it.name, it.archived != 0L, it.sort_key)
    }

    private suspend fun student(id: String): SyncItem? = classesQueries.selectStudentById(id).awaitAsOneOrNull()?.let {
        SyncItem.Student(it.id, it.name, it.sort_key)
    }

    private suspend fun classMember(classId: String, studentId: String): SyncItem? =
        syncRowsQueries.selectClassMemberRow(classId, studentId).awaitAsOneOrNull()?.let {
            SyncItem.ClassMember(it.class_id, it.student_id, it.position.toInt())
        }

    private suspend fun evaluation(id: String): SyncItem? = syncRowsQueries.selectEvaluationRow(id).awaitAsOneOrNull()?.let {
        SyncItem.Evaluation(it.id, it.rubric_id, it.name, it.class_id, it.sort_key)
    }

    private suspend fun rosterRow(evaluationId: String, studentId: String): SyncItem? =
        syncRowsQueries.selectRosterRow(evaluationId, studentId).awaitAsOneOrNull()?.let {
            SyncItem.RosterRow(it.evaluation_id, it.student_id, it.position.toInt(), it.left_class != 0L)
        }

    private suspend fun criterionGrade(evaluationId: String, studentId: String, criterionId: String): SyncItem? =
        syncRowsQueries.selectCriterionGradeRow(evaluationId, studentId, criterionId).awaitAsOneOrNull()?.let {
            SyncItem.CriterionGrade(it.evaluation_id, it.student_id, it.criterion_id, it.level_key, it.exact_percent)
        }
}
