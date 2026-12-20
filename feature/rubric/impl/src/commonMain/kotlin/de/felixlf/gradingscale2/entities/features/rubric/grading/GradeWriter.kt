package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.usecases.rubric.ClearCriterionGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.SetCriterionGradeUseCase
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Serialises every grade write (set / clear) of one grading screen: NonCancellable outside a Mutex (EvaluationWriter
 * pattern), so a tap right before Back still writes and a quick choose → clear lands in order. Not a use case: it
 * holds state (lock, pending map, failure streak).
 */
internal class GradeWriter(
    private val setCriterionGrade: SetCriterionGradeUseCase,
    private val clearCriterionGrade: ClearCriterionGradeUseCase,
    /** The loaded results, else null: read at completion to drop a write the store already shows. */
    private val latestResults: () -> EvaluationResults?,
    private val onFirstFailure: () -> Unit,
) {
    private val writeLock = Mutex()
    private val writeIds = MutableStateFlow(0L)
    private val isFailing = MutableStateFlow(false)
    private val entries = MutableStateFlow<PersistentMap<GradeTarget, PendingGrade>>(persistentMapOf())

    val pending: StateFlow<PersistentMap<GradeTarget, PendingGrade>> = entries.asStateFlow()

    /**
     * Not suspend: puts an InFlight entry for [target] (replacing any older one) before the caller launches [commit],
     * so the very next command already sees it, whatever the dispatcher. [expected] null = a clear.
     */
    fun begin(evaluationId: String, target: GradeTarget, expected: CriterionGrade?): PendingGrade {
        val write = PendingGrade(evaluationId, target, expected, PendingGradePhase.InFlight, writeIds.updateAndGet { it + 1 })
        entries.update { it.putting(target, write) }
        return write
    }

    /**
     * Writes [write] and applies PendingGrades.complete under the lock. A superseded write changes no status, shows no
     * snackbar and leaves the streak alone; a current failure reports [onFirstFailure] once per failure streak.
     */
    suspend fun commit(write: PendingGrade): Unit = withContext(NonCancellable) {
        writeLock.withLock {
            val ok = persist(write)
            // The map the completion was actually applied to (getAndUpdate may retry against a newer one).
            val appliedTo = entries.getAndUpdate { current -> PendingGrades.complete(current, write, ok, latestResults()).entries }
            if (PendingGrades.isCurrent(appliedTo, write)) reportOutcome(ok)
        }
    }

    /** Called from the results flow before stateIn publishes the value. */
    fun prune(results: EvaluationResults) {
        entries.update { PendingGrades.prune(it, results) }
    }

    /** Load of another evaluation: later completions find no entry and are ignored. */
    fun reset() {
        entries.value = persistentMapOf()
        isFailing.value = false
    }

    private suspend fun persist(write: PendingGrade): Boolean {
        val expected = write.expected
        val outcome = if (expected != null) {
            setCriterionGrade(expected)
        } else {
            clearCriterionGrade(write.evaluationId, write.target.studentId, write.target.criterionId)
        }
        return outcome.isSome()
    }

    private fun reportOutcome(ok: Boolean) {
        if (ok) {
            isFailing.value = false
        } else if (!isFailing.getAndUpdate { true }) {
            onFirstFailure()
        }
    }
}
