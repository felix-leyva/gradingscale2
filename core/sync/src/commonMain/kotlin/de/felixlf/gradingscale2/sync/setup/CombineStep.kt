package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.KnownRow

/** In the order in which they can be written: nothing refers to a row that comes later, and nothing in use is removed. */
internal sealed interface CombineStep {
    /** Not a data class: [item] holds names. */
    class Write(val item: SyncItem) : CombineStep

    data class Remove(val key: RowKey) : CombineStep

    /** The row of the look, so that the engine compares with it instead of taking it for news. */
    class Know(val row: KnownRow) : CombineStep
}
