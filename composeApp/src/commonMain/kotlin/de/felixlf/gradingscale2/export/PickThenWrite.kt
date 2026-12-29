package de.felixlf.gradingscale2.export

import arrow.core.Either
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** For platforms with a "Save as" dialog. Closing the export window ends the wait for it, but not a write which started. */
internal suspend fun <Target : Any> pickThenWrite(
    pick: suspend () -> Either<ExportSaveStop, Target>,
    write: suspend (Target) -> Either<SaveFailure, Unit>,
): ExportSaveResult = either {
    val target = pick().mapLeft { SaveFailure(it) }.bind()
    withContext(NonCancellable) { write(target) }.bind()
}.fold(
    ifLeft = { ExportSaveResult.Stopped(it.stop, it.isOlderFileIncomplete) },
    ifRight = { ExportSaveResult.Saved(SavedPlace.Chosen) },
)
