package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.SyncApplyQueries
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSyncExecutor
import de.felixlf.gradingscale2.entities.sync.SyncItem

/** An UPDATE, and an INSERT if it found no row, for each table. */
internal class RowUpserts(
    private val queries: SyncApplyQueries,
    private val classesQueries: ClassesQueries,
    private val rubricSync: RubricSyncExecutor,
) {
    suspend fun upsert(item: SyncItem) {
        when (item) {
            is SyncItem.GradeScale -> upsert(item)
            is SyncItem.Grade -> upsert(item)
            is SyncItem.Rubric -> upsert(item)
            is SyncItem.SchoolClass -> upsert(item)
            is SyncItem.Student -> upsert(item)
            is SyncItem.ClassMember -> upsert(item)
            is SyncItem.Evaluation -> upsert(item)
            is SyncItem.RosterRow -> upsert(item)
            is SyncItem.CriterionGrade -> upsert(item)
        }
    }

    private suspend fun upsert(scale: SyncItem.GradeScale) = with(scale) {
        val updatedRows = queries.updateGradeScaleRow(name, totalPoints, sortKey, sourceShareId, id)
        if (updatedRows == 0L) queries.insertGradeScaleRow(id, name, totalPoints, sortKey, sourceShareId)
    }

    private suspend fun upsert(grade: SyncItem.Grade) = with(grade) {
        val updatedRows = queries.updateGradeRow(name, percentage, scaleId, sortKey, id)
        if (updatedRows == 0L) queries.insertGradeRow(id, name, percentage, scaleId, sortKey)
    }

    private suspend fun upsert(rubric: SyncItem.Rubric) {
        rubricSync.writeRubric(rubric.rubric)
        queries.updateRubricOrigin(rubric.sortKey, rubric.sourceShareId, rubric.rubric.id)
    }

    private suspend fun upsert(schoolClass: SyncItem.SchoolClass) = with(schoolClass) {
        val updatedRows = queries.updateClassRow(name, archived.toLong(), sortKey, id)
        if (updatedRows == 0L) queries.insertClassRow(id, name, archived.toLong(), sortKey)
    }

    private suspend fun upsert(student: SyncItem.Student) = with(student) {
        val updatedRows = queries.updateStudentRow(name, sortKey, id)
        if (updatedRows == 0L) queries.insertStudentRow(id, name, sortKey)
    }

    private suspend fun upsert(member: SyncItem.ClassMember) = with(member) {
        val updatedRows = classesQueries.updateClassStudentPosition(position.toLong(), classId, studentId)
        if (updatedRows == 0L) classesQueries.insertClassStudent(classId, studentId, position.toLong())
    }

    /** A grade on a criterion of another rubric would be on no screen, and go without a word with that rubric. */
    private suspend fun upsert(evaluation: SyncItem.Evaluation) = with(evaluation) {
        val updatedRows = queries.updateEvaluationRow(rubricId, name, classId, sortKey, id)
        if (updatedRows == 0L) {
            queries.insertEvaluationRow(id, rubricId, name, classId, sortKey)
        } else {
            queries.deleteGradesOnOtherRubrics(id, rubricId)
        }
    }

    private suspend fun upsert(row: SyncItem.RosterRow) = with(row) {
        val updatedRows = queries.updateRosterRow(position.toLong(), leftClass.toLong(), evaluationId, studentId)
        if (updatedRows == 0L) queries.insertRosterRow(evaluationId, studentId, position.toLong(), leftClass.toLong())
    }

    private suspend fun upsert(grade: SyncItem.CriterionGrade) = with(grade) {
        val updatedRows = queries.updateCriterionGradeRow(levelKey, exactPercent, evaluationId, studentId, criterionId)
        if (updatedRows == 0L) queries.insertCriterionGradeRow(evaluationId, studentId, criterionId, levelKey, exactPercent)
    }

    private fun Boolean.toLong(): Long = if (this) 1L else 0L
}
