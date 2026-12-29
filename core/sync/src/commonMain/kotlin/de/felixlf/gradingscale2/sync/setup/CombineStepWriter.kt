package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import io.github.aakira.napier.Napier

/**
 * Writes the steps of a plan in their order. Capture must be off: these rows are not changes of the teacher. A row that is
 * refused fails the transaction, because a take-over is whole or not at all.
 */
internal suspend fun SyncTransaction.write(steps: List<CombineStep>) = steps.forEach { step ->
    when (step) {
        is CombineStep.Write -> if (!rowWriter.write(step.item)) refuse(step.item.key.collection)
        is CombineStep.Remove -> rowWriter.delete(step.key)
        is CombineStep.Know -> knownRows.put(step.row)
    }
}

/** Whether a scale is written or removed, so that the last selected one may not be the same any more. */
internal fun List<CombineStep>.changeScales(): Boolean = any { step ->
    val collection = when (step) {
        is CombineStep.Write -> step.item.key.collection
        is CombineStep.Remove -> step.key.collection
        is CombineStep.Know -> null
    }
    collection == SyncCollectionType.GradeScales || collection == SyncCollectionType.Grades
}

private fun refuse(collection: SyncCollectionType): Nothing {
    Napier.e { "The first sign-in could not write a row of $collection" }
    error("A row was refused")
}
