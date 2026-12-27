package de.felixlf.gradingscale2.export

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedExportFile
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Asks for a place and writes, file by file, for platforms with one dialog per file. The first cancel or failure ends
 * it, so a cancelled dialog opens no second one. Two files at the same place would leave only one of them, so a file
 * whose place [isSamePlace] as that of an earlier one, or of one in [taken], fails unwritten.
 *
 * A cancelled caller gets no further dialog, but a write which has started finishes.
 */
internal suspend fun <Target : Any> saveOneByOne(
    files: List<ExportFile>,
    placeOf: (firstTarget: Target) -> SavedPlace,
    pick: suspend (ExportFile) -> Either<ExportSaveStop, Target>,
    write: suspend (Target, ExportFile) -> Either<SaveFailure, SavedExportFile>,
    taken: Collection<Target> = emptyList(),
    isSamePlace: suspend (Target, Target) -> Boolean = { one, other -> one == other },
): ExportSaveResult {
    val saved = LinkedHashMap<Target, SavedExportFile>()
    val failure = files.firstNotNullOfOrNull { file ->
        currentCoroutineContext().ensureActive()
        either {
            val target = pick(file).mapLeft { SaveFailure(it) }.bind()
            ensure((taken + saved.keys).none { isSamePlace(it, target) }) { SaveFailure(ExportSaveStop.Failed) }
            saved[target] = withContext(NonCancellable) { write(target, file) }.bind()
        }.leftOrNull()
    }
    return ExportSaveResult(
        saved = saved.values.toImmutableList(),
        place = saved.keys.firstOrNull()?.let(placeOf) ?: SavedPlace.Chosen,
        stop = failure?.stop,
        isOlderFileIncomplete = failure?.isOlderFileIncomplete ?: false,
    )
}
