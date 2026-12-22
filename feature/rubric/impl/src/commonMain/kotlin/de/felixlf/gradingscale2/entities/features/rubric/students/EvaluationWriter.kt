package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RenameEvaluationUseCase
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Both writes of the evaluation screen go through here: NonCancellable *outside* the lock, so a write that is queued or
 * running when the entry is popped still runs to the end. Renames are stored in the order they were sent, and Delete
 * takes the same lock: after a successful one, queued renames write nothing and report nothing. Created once per loaded
 * evaluation; not a use case: it holds state (Mutex, deleted flag).
 */
internal class EvaluationWriter(
    private val evaluationId: String,
    private val renameEvaluation: RenameEvaluationUseCase,
    private val deleteEvaluation: DeleteEvaluationUseCase,
    private val onRenameFailed: () -> Unit,
) {
    private val writeLock = Mutex()
    private var isDeleted = false

    /** false = failed (reported) or the evaluation was deleted here (not reported). */
    suspend fun rename(name: String): Boolean = withContext(NonCancellable) {
        writeLock.withLock {
            if (isDeleted) return@withLock false
            val renamed = renameEvaluation(evaluationId, name).isSome()
            if (!renamed) onRenameFailed()
            renamed
        }
    }

    suspend fun delete(): Boolean = withContext(NonCancellable) {
        writeLock.withLock {
            val deleted = deleteEvaluation(evaluationId).isSome()
            if (deleted) isDeleted = true
            deleted
        }
    }
}
