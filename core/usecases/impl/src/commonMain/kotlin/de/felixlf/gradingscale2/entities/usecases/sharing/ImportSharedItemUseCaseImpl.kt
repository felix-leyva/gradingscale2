package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.SharedCopyRepository
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.OwnScales
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharedCopy
import de.felixlf.gradingscale2.entities.sharing.SharedCopyPlanner
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricIdGenerator
import kotlinx.collections.immutable.toImmutableMap

internal class ImportSharedItemUseCaseImpl(
    private val sharedCatalog: SharedCatalog,
    private val gradeScaleRepository: GradeScaleRepository,
    private val sharedCopyRepository: SharedCopyRepository,
    private val idGenerator: RubricIdGenerator,
    private val clock: DeviceClock,
) : ImportSharedItemUseCase {
    override suspend fun invoke(id: ShareId, countryName: String): Either<ImportSharedError, ImportedItem> = either {
        // Read again, so that a share which was stopped while the teacher looked at it is not imported.
        val item = sharedCatalog.item(id).mapLeft(ImportSharedError::NotRead).bind()
        val own = ensureNotNull(readOwnScales()) { ImportSharedError.NotSaved }
        val copy = SharedCopyPlanner.plan(item, own, countryName, importedAt = clock(), newId = idGenerator::invoke)
        ensure(sharedCopyRepository.insert(copy).isSome()) { ImportSharedError.NotSaved }
        copy.toImportedItem()
    }

    private suspend fun readOwnScales(): OwnScales? {
        val scales = ReadCap.firstOf(gradeScaleRepository.gradeScales) ?: return null
        val imported = ReadCap.firstOf(sharedCopyRepository.importedItems) ?: return null
        val sources = imported
            .filter { it.type == SharedType.GradeScales }
            .associate { it.itemId to it.shareId }
        return OwnScales(scales, sources.toImmutableMap())
    }

    private fun SharedCopy.toImportedItem() =
        ImportedItem(type, itemId, origin.shareId.value, origin.country, origin.city, origin.importedAt)
}
