package de.felixlf.gradingscale2.entities.usecases.sharing

import de.felixlf.gradingscale2.entities.repositories.SharedCopyRepository
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

internal class GetImportedItemsUseCaseImpl(
    private val sharedCopyRepository: SharedCopyRepository,
    private val sharingAvailability: SharingAvailability,
) : GetImportedItemsUseCase {
    override fun invoke(): Flow<ImmutableList<ImportedItem>> =
        if (sharingAvailability.isAvailable) sharedCopyRepository.importedItems else flowOf(persistentListOf())
}
