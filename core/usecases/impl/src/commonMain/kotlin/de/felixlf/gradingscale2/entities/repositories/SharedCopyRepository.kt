package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.SharedCopy
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

internal interface SharedCopyRepository {
    val importedItems: Flow<ImmutableList<ImportedItem>>

    suspend fun insert(copy: SharedCopy): Option<Unit>
}
