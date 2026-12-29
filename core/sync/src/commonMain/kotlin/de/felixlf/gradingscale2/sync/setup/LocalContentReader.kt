package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.collections.immutable.toImmutableList

/** Everything this device has stored, as one moment has it. A damaged rubric is only among the stored rubrics. */
internal suspend fun SyncTransaction.localContent(): LocalContent {
    val rows = SyncCollectionType.entries
        .flatMap { localData.keys(it) }
        .mapNotNull { (localRows.read(it) as? LocalRow.Present)?.item }
    return LocalContent(rows.toImmutableList(), localData.storedRubrics())
}
