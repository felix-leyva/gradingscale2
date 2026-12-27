package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Either
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.ExportFile

/**
 * Everything the teacher stored, as one JSON document named `gradingscale-<date>.json` (date in UTC). Rows too damaged for
 * the app to show are included as stored.
 */
fun interface ExportDataAsJsonUseCase {
    suspend operator fun invoke(): Either<DataExportError, ExportFile>
}
