package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import arrow.core.None
import arrow.core.Option
import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.entities.daos.TransitionalEvaluationClassDao
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.withContext

/** Transitional until #22: each old per-evaluation edit becomes one transaction over evaluation and class tables. */
internal class TransitionalEvaluationClassDaoImpl(
    private val rubricQueries: RubricQueries,
    private val classesQueries: ClassesQueries,
    private val dispatcherProvider: DispatcherProvider,
    private val syncExecutor: SchoolClassSyncExecutor,
    private val rosterSync: RosterSyncSql,
) : TransitionalEvaluationClassDao {
    override suspend fun removeRosterStudent(evaluationId: String, studentId: String): Option<Unit> =
        writeInTransaction {
            val classId = rubricQueries.selectClassIdForEvaluation(evaluationId).awaitAsOneOrNull()
            val onRoster = rubricQueries.studentExistsInEvaluation(evaluationId, studentId).awaitAsOneOrNull() != null
            if (classId == null || !onRoster) return@writeInTransaction false
            rubricQueries.deleteGradesForStudent(evaluation_id = evaluationId, student_id = studentId)
            classesQueries.deleteRosterRow(evaluation_id = evaluationId, student_id = studentId)
            if (classesQueries.isClassMember(classId, studentId).awaitAsOneOrNull() != null) {
                syncExecutor.removeMember(classId, studentId)
            }
            true
        }

    override suspend fun updateDetails(evaluationId: String, name: String, className: String): Option<Unit> =
        writeInTransaction {
            val classId = rubricQueries.selectClassIdForEvaluation(evaluationId).awaitAsOneOrNull()
                ?: return@writeInTransaction false
            rubricQueries.updateEvaluationName(name = name, id = evaluationId)
            classesQueries.updateClassName(name = className, id = classId)
            true
        }

    override suspend fun insertWithNewClass(evaluation: Evaluation, newClass: SchoolClass): Option<Unit> {
        val isValid = EvaluationStructureValidator.isValid(evaluation) &&
            SchoolClassStructureValidator.isValid(newClass) &&
            evaluation.classId == newClass.id
        if (!isValid) return None
        return writeInTransaction {
            isInsertable(evaluation, newClass) &&
                syncExecutor.upsertClass(newClass, emptyList()) &&
                rosterSync.insertEvaluationWithRoster(evaluation)
        }
    }

    private suspend fun isInsertable(evaluation: Evaluation, newClass: SchoolClass): Boolean =
        rubricQueries.selectRubricById(evaluation.rubricId).awaitAsOneOrNull() != null &&
            classesQueries.selectClassById(newClass.id).awaitAsOneOrNull() == null &&
            rubricQueries.selectClassIdForEvaluation(evaluation.id).awaitAsOneOrNull() == null

    /** [write] returns false to refuse: the transaction is rolled back and the result is None. */
    private suspend fun writeInTransaction(write: suspend () -> Boolean): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                rubricQueries.transactionWithResult {
                    if (!write()) rollback(false)
                    true
                }
            }.filter { written -> written }.map {}
        }
}
