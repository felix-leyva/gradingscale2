package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.usecases.rubric.SaveEditedRubricUseCase

/**
 * The auto-saver's write: restores stashed grades whose criterion is a leaf again and stashes the grades this write
 * deleted. Refused restores never fail the write, so one bad grade cannot block later saves or Back. A failed write is
 * reported once per failure streak; an action that flushes and reports its own outcome (Back, Duplicate, Use for
 * evaluation) wraps the flush in [reportingFailureItself], so one tap never shows two snackbars.
 * Only called inside the saver's serialised write, so its state needs no lock.
 */
internal class EditedRubricWriter(
    private val saveEditedRubric: SaveEditedRubricUseCase,
    private val onSaved: () -> Unit,
    private val onFirstFailure: () -> Unit,
) {
    private var stash = RemovedGradesStash()
    private var isFailureReported = false

    suspend fun write(rubric: Rubric): Boolean {
        val restore = stash.restorableFor(rubric.leafCriterionIds)
        return saveEditedRubric(rubric, restore).fold(
            ifEmpty = {
                if (!isFailureReported) onFirstFailure()
                isFailureReported = true
                false
            },
            ifSome = { save ->
                stash = stash.afterSave(restore, save)
                isFailureReported = false
                onSaved()
                true
            },
        )
    }

    suspend fun reportingFailureItself(flush: suspend () -> Boolean): Boolean {
        val wasReported = isFailureReported
        isFailureReported = true
        // A successful flush ends any failure streak, also when it had nothing left to write.
        return flush().also { flushed -> isFailureReported = if (flushed) false else wasReported }
    }
}
