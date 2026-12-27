package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Either
import de.felixlf.gradingscale2.entities.features.export.CsvDialect
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.GradesCsvExport
import de.felixlf.gradingscale2.entities.features.export.GradesCsvTexts

/**
 * Pupil grades as one CSV file named `gradingscale-grades-<date>.csv` (date in UTC): one row per evaluation and listed
 * student, with the results the app shows.
 *
 * It reads several streams one after another (the evaluations first, then their grades), so it is not one snapshot: a
 * change stored meanwhile can show in a part of the file only. Every read is capped, so a very large or slow database can
 * give [DataExportError.ReadFailed].
 */
fun interface ExportGradesAsCsvUseCase {
    /** [texts] come from the caller: no user-facing strings below the UI (same pattern as TableHeaders). */
    suspend operator fun invoke(texts: GradesCsvTexts, dialect: CsvDialect): Either<DataExportError, GradesCsvExport>
}
