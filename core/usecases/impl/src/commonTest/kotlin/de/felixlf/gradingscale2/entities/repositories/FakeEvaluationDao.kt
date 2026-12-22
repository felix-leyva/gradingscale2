package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.EvaluationDao
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal class FakeEvaluationDao(
    private val state: FakeRubricStateHolder,
) : EvaluationDao {
    override fun getAllEvaluations(): Flow<ImmutableList<Evaluation>> =
        state.snapshot.map { snap -> snap.evaluations.map { FakeClassRoster.join(snap, it) }.toImmutableList() }.distinctUntilChanged()

    override fun getEvaluationsByRubricId(rubricId: String): Flow<ImmutableList<Evaluation>> =
        state.snapshot
            .map { snap -> snap.evaluations.filter { it.rubricId == rubricId }.map { FakeClassRoster.join(snap, it) }.toImmutableList() }
            .distinctUntilChanged()

    override fun getEvaluationById(id: String): Flow<Evaluation?> =
        state.snapshot
            .map { snap -> snap.evaluations.firstOrNull { it.id == id }?.let { FakeClassRoster.join(snap, it) } }
            .distinctUntilChanged()

    override suspend fun upsertEvaluation(evaluation: Evaluation): Option<Unit> = option {
        state.writes += "upsertEvaluation"
        ensure(!state.shouldFail)
        val snap = state.snapshot.value
        ensure(snap.rubrics.any { it.id == evaluation.rubricId })
        val previous = snap.evaluations.firstOrNull { it.id == evaluation.id }
        if (previous == null) {
            val schoolClass = ensureNotNull(snap.classes.firstOrNull { it.id == evaluation.classId })
            val inserted = evaluation.copy(className = "", students = FakeClassRoster.rosterOf(snap, schoolClass))
            state.snapshot.update { it.copy(evaluations = (it.evaluations + inserted).toImmutableList()) }
        } else {
            ensure(previous.classId == evaluation.classId)
            val updated = previous.copy(rubricId = evaluation.rubricId, name = evaluation.name)
            state.snapshot.update { current ->
                current.copy(
                    evaluations = current.evaluations.map { if (it.id == evaluation.id) updated else it }.toImmutableList(),
                    grades = if (previous.rubricId == evaluation.rubricId) {
                        current.grades
                    } else {
                        current.grades.filterNot { it.evaluationId == evaluation.id }.toImmutableList()
                    },
                )
            }
        }
    }

    override suspend fun renameEvaluation(evaluationId: String, name: String): Option<Unit> = option {
        state.writes += "renameEvaluation"
        ensure(!state.shouldFail)
        ensure(state.snapshot.value.evaluations.any { it.id == evaluationId })
        state.snapshot.update { current ->
            current.copy(
                evaluations = current.evaluations.map { if (it.id == evaluationId) it.copy(name = name) else it }.toImmutableList(),
            )
        }
    }

    override suspend fun deleteEvaluation(evaluationId: String): Option<Unit> = option {
        state.writes += "deleteEvaluation"
        ensure(!state.shouldFail)
        ensure(state.snapshot.value.evaluations.any { it.id == evaluationId })
        state.snapshot.update { current ->
            current.copy(
                evaluations = current.evaluations.filterNot { it.id == evaluationId }.toImmutableList(),
                grades = current.grades.filterNot { it.evaluationId == evaluationId }.toImmutableList(),
            )
        }
    }
}
