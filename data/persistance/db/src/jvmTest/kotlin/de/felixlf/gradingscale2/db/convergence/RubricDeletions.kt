package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SyncedTable

/** Which rubrics teachers deleted, also those that came back and were deleted again, and which evaluations may bring them back. */
internal class RubricDeletions {
    /** See [EvaluationPlaces.outside]. */
    var evaluationsOutside: suspend (device: String, rubricId: String) -> Set<String> = { _, _ -> error("The run named no places") }

    /** See [EvaluationPlaces.refusedDeletions]. */
    var refusedDeletions: suspend (device: String, rubricId: String) -> Set<String> = { _, _ -> error("The run named no places") }

    private val deletions = mutableListOf<RubricDeletion>()
    private val evaluationsDeletedOn = mutableMapOf<String, MutableSet<String>>()
    private val rubricsAtLastLook = mutableMapOf<String, Set<String>>()

    /** By the run, which knows all devices and the server. */
    fun lookIn(places: EvaluationPlaces) {
        evaluationsOutside = places::outside
        refusedDeletions = places::refusedDeletions
    }

    /** One change of a teacher on [device]. */
    suspend fun record(device: String, before: StoredTables, after: StoredTables) {
        look(device, after.rubrics.keys)
        (after.of(SyncedTable.EVALUATION) - before.of(SyncedTable.EVALUATION)).forEach { evaluation ->
            of(evaluation["rubric_id"]!!).forEach { it.noteUse(device, evaluation["id"]!!) }
        }
        val deletedHere = evaluationsDeletedOn.getOrPut(device) { mutableSetOf() }
        deletedHere += before.rubricOfEvaluation.keys - after.rubricOfEvaluation.keys
        deletions += (before.rubrics.keys - after.rubrics.keys).map { rubricId ->
            RubricDeletion(
                rubricId = rubricId,
                device = device,
                outside = evaluationsOutside(device, rubricId) - deletedHere,
                // What the restore took is no work of a teacher: an offline edit of such an evaluation keeps it and its rubric.
                gone = if (device == RESTORE) emptySet() else deletedHere.toSet(),
            )
        }
    }

    /** Which rubrics [device] has now, whoever took the others away. */
    fun look(device: String, rubricIds: Set<String>) {
        val lost = rubricsAtLastLook.put(device, rubricIds).orEmpty() - rubricIds
        lost.flatMap(::of).forEach { it.noteLost(device) }
    }

    /**
     * Whether the server refuses now what the teacher deleted on [device], the evaluation, while the rubric is dead there. That
     * the deletion of the evaluation is merely not sent yet explains nothing: the engine may never send that of the rubric first.
     */
    suspend fun lookAtRefusals(device: String) = deletions.filter { it.device == device }.forEach { deletion ->
        val deletedHere = evaluationsDeletedOn[device].orEmpty()
        deletion.noteRefused(refusedDeletions(device, deletion.rubricId).filter { it in deletedHere }.toSet())
    }

    fun isReturnExplained(rubricId: String): Boolean = of(rubricId).any { it.isReturnExplained() }

    private fun of(rubricId: String): List<RubricDeletion> = deletions.filter { it.rubricId == rubricId }

    companion object {
        /** The device of a ledger to which everything belongs that a restore of the account changed. */
        const val RESTORE = "restore"
    }
}
