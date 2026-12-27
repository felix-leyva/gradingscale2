package de.felixlf.gradingscale2.entities.features.dataexport

import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.usecases.ExportDataAsJsonUseCase
import de.felixlf.gradingscale2.entities.usecases.ExportGradesAsCsvUseCase

internal class ExportFilesBuilder(
    private val exportDataAsJson: ExportDataAsJsonUseCase,
    private val exportGradesAsCsv: ExportGradesAsCsvUseCase,
) {
    /** In the order of [kinds]. Each file is read on its own, so grades which cannot be read never cost the backup. */
    suspend operator fun invoke(kinds: List<ExportKind>, command: ExportCommand.Export): Map<ExportKind, ExportFile> =
        kinds.mapNotNull { kind -> build(kind, command)?.let { kind to it } }.toMap()

    private suspend fun build(kind: ExportKind, command: ExportCommand.Export): ExportFile? = when (kind) {
        ExportKind.Everything -> exportDataAsJson().getOrNull()
        ExportKind.Grades -> exportGradesAsCsv(command.texts, csvDialectFor(command.decimalSeparator)).getOrNull()?.file
    }
}
