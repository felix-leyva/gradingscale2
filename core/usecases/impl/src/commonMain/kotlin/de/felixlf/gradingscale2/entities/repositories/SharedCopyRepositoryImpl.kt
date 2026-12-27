package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.SharedCopyDao
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.SharedCopy
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

internal class SharedCopyRepositoryImpl(private val sharedCopyDao: SharedCopyDao) : SharedCopyRepository {
    override val importedItems: Flow<ImmutableList<ImportedItem>> =
        sharedCopyDao.getImportedItems().retryTransientErrors("imported items")

    override suspend fun insert(copy: SharedCopy): Option<Unit> = sharedCopyDao.insert(copy)
}
