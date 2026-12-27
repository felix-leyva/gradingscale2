package de.felixlf.gradingscale2.entities.usecases.sharing

import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/** The stored items which are copies of shares. Empty while this build shows nothing about sharing. */
fun interface GetImportedItemsUseCase {
    operator fun invoke(): Flow<ImmutableList<ImportedItem>>
}
