package de.felixlf.gradingscale2.daosimpl

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.TransitionalEvaluationClassDao
import de.felixlf.gradingscale2.entities.daos.rubric.EvaluationStructureValidator
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.store.RubricStore
import de.felixlf.gradingscale2.store.RubricStoreData
import de.felixlf.gradingscale2.store.StoredEvaluation
import kotlinx.collections.immutable.toPersistentList

/** Transitional until #22: each old per-evaluation edit is one RubricStore.update, mirroring the SQL implementation. */
internal class TransitionalEvaluationClassDaoStoreImpl(
    private val rubricStore: RubricStore,
) : TransitionalEvaluationClassDao {
    override suspend fun removeRosterStudent(evaluationId: String, studentId: String): Option<Unit> =
        rubricStore.update { current ->
            option {
                val evaluation = ensureNotNull(current.evaluations.firstOrNull { it.id == evaluationId })
                ensure(evaluation.roster.any { it.studentId == studentId })
                val withoutRow = removeRowAndGrades(current, evaluation, studentId)
                val isMember = current.classes.any { it.id == evaluation.classId && studentId in it.studentIds }
                if (isMember) SchoolClassStoreMutations.removeMember(withoutRow, evaluation.classId, studentId) else withoutRow
            }
        }

    override suspend fun updateDetails(evaluationId: String, name: String, className: String): Option<Unit> =
        rubricStore.update { current ->
            option {
                val evaluation = ensureNotNull(current.evaluations.firstOrNull { it.id == evaluationId })
                current.copy(
                    evaluations = current.evaluations.map { if (it.id == evaluationId) it.copy(name = name) else it }.toPersistentList(),
                    classes = current.classes.map { if (it.id == evaluation.classId) it.copy(name = className) else it }.toPersistentList(),
                )
            }
        }

    override suspend fun insertWithNewClass(evaluation: Evaluation, newClass: SchoolClass): Option<Unit> =
        rubricStore.update { current ->
            option {
                ensure(EvaluationStructureValidator.isValid(evaluation) && evaluation.classId == newClass.id)
                ensure(current.rubrics.any { it.id == evaluation.rubricId })
                ensure(current.classes.none { it.id == newClass.id } && current.evaluations.none { it.id == evaluation.id })
                val withClass = SchoolClassStoreMutations.upsertClass(current, newClass, emptyList()).bind()
                withClass.copy(evaluations = withClass.evaluations.add(RosterStoreMutations.newEvaluation(evaluation, newClass)))
            }
        }

    private fun removeRowAndGrades(current: RubricStoreData, evaluation: StoredEvaluation, studentId: String): RubricStoreData {
        val updated = evaluation.copy(roster = evaluation.roster.removeAll { it.studentId == studentId })
        return current.copy(
            evaluations = current.evaluations.map { if (it.id == evaluation.id) updated else it }.toPersistentList(),
            criterionGrades = current.criterionGrades
                .filterNot { it.evaluationId == evaluation.id && it.studentId == studentId }
                .toPersistentList(),
        )
    }
}
