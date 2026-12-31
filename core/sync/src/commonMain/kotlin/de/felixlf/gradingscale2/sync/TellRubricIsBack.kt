package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.entities.sync.store.NewNotice
import de.felixlf.gradingscale2.entities.sync.store.RowNames
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Call it when the rubric is stored. [deviceId]: see [DeletedWhere]. Without a name there is no notice: throwing would undo the
 * return of the rubric.
 */
internal suspend fun SyncTransaction.tellRubricIsBack(rubricKey: RowKey, deleted: DeletedWhere, deviceId: String?) {
    val name = RowNames(localRows).nameOf(rubricKey) ?: return
    notices.put(NewNotice.RubricIsBack(rubricKey, name, deleted), deviceId)
}
