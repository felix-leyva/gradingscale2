package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Either
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.ShareId

/**
 * Stores a shared grade scale or rubric as the teacher's own copy. Later changes or removal of the share do not reach it.
 * A rubric uses a scale the teacher already has if it is the same one.
 */
fun interface ImportSharedItemUseCase {
    /** [countryName] only tells a new scale apart from one which already has its name. */
    suspend operator fun invoke(id: ShareId, countryName: String): Either<ImportSharedError, ImportedItem>
}
