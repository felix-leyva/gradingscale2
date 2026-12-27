package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Either
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.ExportSummary

/**
 * Why: the export screen says what the file will hold, so it counts the same rows [ExportDataAsJsonUseCase] writes,
 * damaged ones included.
 */
fun interface GetExportSummaryUseCase {
    suspend operator fun invoke(): Either<DataExportError, ExportSummary>
}
