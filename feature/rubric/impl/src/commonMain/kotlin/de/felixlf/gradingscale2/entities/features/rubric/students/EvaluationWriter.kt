package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.rubric.EvaluationEdit
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EditEvaluationUseCase
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Every write of the evaluation screen goes through here: NonCancellable *outside* the lock, so a write that is queued
 * or running when the entry is popped still runs to the end; Delete takes the same lock, so an edit that read before
 * the delete cannot write afterwards (upsert would re-insert the evaluation). After a successful delete, queued edits
 * write nothing and report nothing. Not a use case: it holds state (Mutex, deleted flag).
 *
 * The reads under the lock go through the repository's retryTransientErrors, which retries forever. Only the reads are
 * capped, so a read that never answers becomes a failed write instead of a lock that is never released: [beforeWrite]
 * (a removal's fresh results) here at [READ_TIMEOUT_MILLIS], the stored-evaluation read inside EditEvaluationUseCase.
 * The write itself is never capped: a slow write that commits is reported as written (and keeps its Undo).
 */
internal class EvaluationWriter(
    private val evaluationId: String,
    private val editEvaluation: EditEvaluationUseCase,
    private val deleteEvaluation: DeleteEvaluationUseCase,
    private val onEditFailed: () -> Unit,
) {
    private val writeLock = Mutex()
    private var isDeleted = false

    /** Runs [beforeWrite] (e.g. a fresh re-read) and the edit under one lock hold; false = refused or failed. */
    suspend fun edit(edit: EvaluationEdit, beforeWrite: suspend () -> Boolean = { true }): Boolean = withContext(NonCancellable) {
        writeLock.withLock {
            if (isDeleted) return@withLock false
            val outcome = attempt(edit, beforeWrite)
            if (outcome == Outcome.Failed) onEditFailed()
            outcome == Outcome.Written
        }
    }

    suspend fun delete(): Boolean = withContext(NonCancellable) {
        writeLock.withLock {
            val deleted = deleteEvaluation(evaluationId).isSome()
            if (deleted) isDeleted = true
            deleted
        }
    }

    private suspend fun attempt(edit: EvaluationEdit, beforeWrite: suspend () -> Boolean): Outcome =
        when (withTimeoutOrNull(READ_TIMEOUT_MILLIS) { beforeWrite() }) {
            null -> Outcome.Failed
            false -> Outcome.Refused
            true -> if (editEvaluation(evaluationId, edit).isSome()) Outcome.Written else Outcome.Failed
        }

    private enum class Outcome { Written, Refused, Failed }

    companion object {
        const val READ_TIMEOUT_MILLIS: Long = EditEvaluationUseCase.READ_TIMEOUT_MILLIS
    }
}
