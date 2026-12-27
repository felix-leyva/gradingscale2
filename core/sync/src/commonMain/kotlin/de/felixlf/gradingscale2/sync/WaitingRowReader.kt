package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/** Reads the [WaitingRowSituation] of a row. [wantedClasses]: see the function of this name. */
internal class WaitingRowReader(
    private val transaction: SyncTransaction,
    private val wantedClasses: Set<RowKey>,
) {
    /** [parked]: all server rows that this device holds back. [deletedNow]: rows whose deletion this pass has marked. */
    suspend fun situationOf(row: WaitingRow, parked: Map<RowKey, RemoteRow>, deletedNow: Set<RowKey>): WaitingRowSituation {
        val item = row.item
        val missing = item.parents.filterNot { isStored(it) }
        val canComeBack = missing.all { canComeBack(item, it) }
        val rubricKey = (item as? SyncItem.CriterionGrade)?.let { transaction.localRows.rubricKeyOf(it) }
        val rubric = rubricKey?.let { LocalVersion.read(transaction, it, transaction.knownRows.find(it)) }
        val hasCriterion = item !is SyncItem.CriterionGrade || item.criterionId in rubric?.row?.leafCriterionIds.orEmpty()
        // A newer version of a stored parent takes no place away, but that of an evaluation can have another rubric
        val doubtfulParents = if (item is SyncItem.CriterionGrade) item.parents else missing
        val isDoubtful = row.remote.isNewerSchema || isStored(row.key) || rubricKey in parked ||
            doubtfulParents.any { parked[it]?.isAlive == true } || missing.any { !canComeBack(item, it) && it in wantedClasses }
        return WaitingRowSituation(
            isInDoubt = isDoubtful,
            hasDeadParent = missing.any { !canComeBack(item, it) && (it in deletedNow || isDead(it)) },
            canBringClassBack = item is SyncItem.Evaluation && missing.size == 1 && canComeBack && contentOfClass(missing.first()) != null,
            hasLostCriterion = !hasCriterion && canComeBack && rubric?.change == RowChange.Nothing,
            missesOnlyRosterRow = item is SyncItem.CriterionGrade && hasCriterion && missing.isNotEmpty() && canComeBack,
            hasPlace = hasCriterion && missing.isEmpty(),
        )
    }

    /** From the server's last version: its tombstone carries it too. Null if this device never had it. */
    suspend fun contentOfClass(classKey: RowKey): SyncItem? =
        transaction.knownRows.find(classKey)?.base?.let { SyncBase.read(classKey, it).getOrNull() }

    /** A damaged row is stored: the server's copy may repair it. */
    private suspend fun isStored(key: RowKey): Boolean = transaction.localRows.read(key) != LocalRow.Gone

    private suspend fun isDead(key: RowKey): Boolean = transaction.knownRows.find(key)?.isDeleted == true

    private fun canComeBack(item: SyncItem, parent: RowKey): Boolean = when (item) {
        is SyncItem.Evaluation -> parent.collection == SyncCollectionType.Classes
        is SyncItem.CriterionGrade -> parent.collection == SyncCollectionType.RosterRows
        else -> false
    }
}
