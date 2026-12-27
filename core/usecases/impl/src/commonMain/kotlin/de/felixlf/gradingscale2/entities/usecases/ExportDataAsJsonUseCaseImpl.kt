package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Either
import de.felixlf.gradingscale2.BuildConfigs
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.DataExportJson
import de.felixlf.gradingscale2.entities.features.export.DataSnapshot
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.isoDate
import de.felixlf.gradingscale2.entities.repositories.DataExportRepository
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.withContext
import kotlin.time.Clock

internal class ExportDataAsJsonUseCaseImpl(
    private val dataExportRepository: DataExportRepository,
    private val dispatcherProvider: DispatcherProvider,
) : ExportDataAsJsonUseCase {
    override suspend fun invoke(): Either<DataExportError, ExportFile> = withContext(dispatcherProvider.io) {
        dataExportRepository.readSnapshot()
            .toEither { DataExportError.ReadFailed }
            .map(::jsonFile)
    }

    private fun jsonFile(snapshot: DataSnapshot): ExportFile {
        val exportedAt = Clock.System.now().toString()
        return ExportFile(
            name = "gradingscale-${exportedAt.isoDate()}.json",
            mimeType = "application/json",
            content = DataExportJson.encode(snapshot, exportedAt = exportedAt, appVersionCode = BuildConfigs.VERSION_CODE),
        )
    }
}
