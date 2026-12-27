package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Either
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.DataSnapshot
import de.felixlf.gradingscale2.entities.features.export.ExportSummary
import de.felixlf.gradingscale2.entities.repositories.DataExportRepository
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.withContext

internal class GetExportSummaryUseCaseImpl(
    private val dataExportRepository: DataExportRepository,
    private val dispatcherProvider: DispatcherProvider,
) : GetExportSummaryUseCase {
    override suspend fun invoke(): Either<DataExportError, ExportSummary> = withContext(dispatcherProvider.io) {
        dataExportRepository.readSnapshot()
            .toEither { DataExportError.ReadFailed }
            .map(::summaryOf)
    }

    private fun summaryOf(snapshot: DataSnapshot): ExportSummary {
        val rowCounts = snapshot.tables.associate { it.name to it.rows.size }
        return ExportSummary(
            rubrics = rowCounts["rubric"] ?: 0,
            classes = rowCounts["school_class"] ?: 0,
            students = rowCounts["student"] ?: 0,
            evaluations = rowCounts["evaluation"] ?: 0,
        )
    }
}
