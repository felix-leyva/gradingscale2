package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.usecases.rubric.SaveEditedRubricUseCase
import kotlinx.collections.immutable.persistentMapOf

/**
 * The auto-saver's write: restores stashed grades whose criterion is a leaf again and stashes the grades this write
 * deleted. Refused restores never fail the write, so one bad grade cannot block later saves or Back. A failed write is
 * reported once per failure streak; an action that flushes and reports its own outcome (Back, Duplicate, Use for
 * evaluation) wraps the flush in [reportingFailureItself], so one tap never shows two snackbars.
 * Each write names what it is based on, so that changes stored by others meanwhile survive: the rubric as [opened], then
 * the editor's own copy of the last successful write, never what storage made of it (SaveEditedRubricUseCase), or what it
 * [tookIn] from another device. With each base go the [SeenTexts], because these three are the only places where texts meet
 * storage. [opened] comes before any write; writes and [tookIn] are serialised by the saver, so the state needs no lock.
 */
internal class EditedRubricWriter(
    private val saveEditedRubric: SaveEditedRubricUseCase,
    private val onSaved: () -> Unit,
    private val onFirstFailure: () -> Unit,
) {
    private var stash = RemovedGradesStash()
    private var isFailureReported = false

    /** By rubric id, so that a late write of one rubric is never compared with another one. */
    private var bases = persistentMapOf<String, Rubric>()
    private var seenTexts = persistentMapOf<String, SeenTexts>()

    fun opened(stored: Rubric) {
        bases = bases.putting(stored.id, stored)
        seenTexts = seenTexts.putting(stored.id, SeenTexts.of(stored))
    }

    fun baseOf(rubricId: String): Rubric = bases.getValue(rubricId)

    fun seenTexts(rubricId: String): SeenTexts = seenTexts.getValue(rubricId)

    /**
     * The working copy is now [merged], which contains [stored]. With other criteria the Undo of a deletion has ended, and what was
     * stashed for it could replace newer grades of the other device.
     */
    fun tookIn(stored: Rubric, merged: Rubric, hasOtherCriteria: Boolean) {
        val seen = seenTexts(stored.id).tookIn(base = baseOf(stored.id), stored = stored, merged = merged)
        seenTexts = seenTexts.putting(stored.id, seen)
        bases = bases.putting(stored.id, stored)
        if (hasOtherCriteria) stash = RemovedGradesStash()
    }

    suspend fun write(rubric: Rubric): Boolean {
        val restore = stash.restorableFor(rubric.leafCriterionIds)
        return saveEditedRubric(bases.getValue(rubric.id), rubric, restore).fold(
            ifEmpty = {
                if (!isFailureReported) onFirstFailure()
                isFailureReported = true
                false
            },
            ifSome = { save ->
                stash = stash.afterSave(restore, save)
                bases = bases.putting(rubric.id, rubric)
                seenTexts = seenTexts.putting(rubric.id, seenTexts(rubric.id).saved(rubric))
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
