package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Brings back the deleted class and rubric that a waiting evaluation needs, from the content that `sync_row` keeps. Whether the
 * deletion was made here and is still unsent, or the server has it, makes no difference.
 */
internal class ParentsReturn(
    private val transaction: SyncTransaction,
    private val reader: WaitingRowReader,
) {
    private val classReturn = ClassReturn(transaction)

    /** Those that miss no class are left out. */
    suspend fun byMissingClass(evaluations: List<WaitingRow>): Map<RowKey, List<WaitingRow>> =
        byParent(evaluations, SyncCollectionType.Classes).filterKeys { isMissing(it) }

    /** Those that miss a class are left out: they come back with it, or it was refused and they wait with it. */
    suspend fun byOnlyMissingRubric(evaluations: List<WaitingRow>): Map<RowKey, List<WaitingRow>> =
        byParent(evaluations.filter { missingParentsOf(it).size == 1 }, SyncCollectionType.Rubrics).filterKeys { isMissing(it) }

    /** Every parent that [evaluations] miss, each once. The content of all of them has to be known. */
    suspend fun bringBack(evaluations: List<WaitingRow>) =
        evaluations.flatMap { missingParentsOf(it) }.distinct().forEach { bringBack(it) }

    private fun byParent(evaluations: List<WaitingRow>, collection: SyncCollectionType): Map<RowKey, List<WaitingRow>> =
        evaluations.groupBy { row -> row.item.parents.first { it.collection == collection } }

    private suspend fun missingParentsOf(evaluation: WaitingRow): List<RowKey> = evaluation.item.parents.filter { isMissing(it) }

    private suspend fun isMissing(key: RowKey): Boolean = transaction.localRows.read(key) == LocalRow.Gone

    /**
     * What the server has as deleted, or in another version, is sent. If it still has exactly this, the deletion was never sent
     * and ends here; one that was refused would else stay listed as a change that could not be sent.
     */
    private suspend fun bringBack(key: RowKey) {
        transaction.rowWriter.write(checkNotNull(reader.contentOf(key)))
        val change = RowChange.between(transaction.localRows.read(key), transaction.knownRows.find(key))
        if (change == RowChange.Nothing) transaction.changes.drop(key) else transaction.recordChanged(listOf(key))
    }

    /** Call it when [evaluations] and their rosters are stored again: they name the members. */
    suspend fun completeClass(classKey: RowKey, evaluations: List<WaitingRow>) {
        classReturn.completeMembers(classKey)
        val devices = evaluations.associate { it.key to it.upsert.by }
        classReturn.tell(classKey, wasDeletedHere = true) { evaluationKey -> devices[evaluationKey] }
    }
}
