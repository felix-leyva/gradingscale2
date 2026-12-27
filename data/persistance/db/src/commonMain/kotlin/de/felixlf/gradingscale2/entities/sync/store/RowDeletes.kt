package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.GradeScaleQueries
import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.SyncApplyQueries
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSyncExecutor
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType

/** Child first, and never a cascade over two tables, of which SQLDelight would not tell the open screens. */
internal class RowDeletes(
    private val scaleQueries: GradeScaleQueries,
    private val rubricQueries: RubricQueries,
    private val classesQueries: ClassesQueries,
    private val applyQueries: SyncApplyQueries,
    private val rubricSync: RubricSyncExecutor,
) {
    suspend fun delete(key: RowKey) {
        val ids = key.components
        when (key.collection) {
            SyncCollectionType.GradeScales -> deleteGradeScale(id = ids[0])
            SyncCollectionType.Grades -> scaleQueries.deleteGradesByUuid(uuid = ids[0])
            SyncCollectionType.Rubrics -> rubricSync.removeRubric(rubricId = ids[0])
            SyncCollectionType.Classes -> deleteClass(id = ids[0])
            SyncCollectionType.Students -> deleteStudent(id = ids[0])
            SyncCollectionType.ClassMembers -> classesQueries.deleteClassStudent(class_id = ids[0], student_id = ids[1])
            SyncCollectionType.Evaluations -> deleteEvaluation(id = ids[0])
            SyncCollectionType.RosterRows -> deleteRosterRow(evaluationId = ids[0], studentId = ids[1])
            SyncCollectionType.CriterionGrades ->
                rubricQueries.deleteCriterionGrade(evaluation_id = ids[0], student_id = ids[1], criterion_id = ids[2])
        }
    }

    private suspend fun deleteGradeScale(id: String) {
        scaleQueries.deleteGradesByScaleId(id)
        scaleQueries.deleteGradeScaleById(id)
    }

    private suspend fun deleteClass(id: String) {
        classesQueries.deleteClassStudentsByClassId(id)
        classesQueries.deleteClassById(id)
    }

    private suspend fun deleteStudent(id: String) {
        classesQueries.deleteGradesForStudentEverywhere(id)
        classesQueries.deleteRosterRowsForStudent(id)
        classesQueries.deleteClassStudentsByStudentId(id)
        classesQueries.deleteStudentById(id)
    }

    private suspend fun deleteEvaluation(id: String) {
        rubricQueries.deleteGradesForEvaluation(id)
        rubricQueries.deleteStudentsByEvaluationId(id)
        rubricQueries.deleteEvaluationById(id)
    }

    private suspend fun deleteRosterRow(evaluationId: String, studentId: String) {
        rubricQueries.deleteGradesForStudent(evaluation_id = evaluationId, student_id = studentId)
        applyQueries.deleteRosterRow(evaluation_id = evaluationId, student_id = studentId)
    }
}
