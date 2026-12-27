package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.SharedCopy
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/** The one write of an import, and where the stored copies came from. */
interface SharedCopyDao {
    /**
     * Writes scale, rubric and origin in one transaction. It only inserts: None, with nothing written, if an id is taken
     * or a reused scale is gone.
     */
    suspend fun insert(copy: SharedCopy): Option<Unit>

    /** Every stored item with a source, also those whose origin this device does not know; the newest copy of a type first. */
    fun getImportedItems(): Flow<ImmutableList<ImportedItem>>
}
