package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.features.export.CsvDialect
import de.felixlf.gradingscale2.entities.features.export.CsvWriter
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.GradesCsvCells
import de.felixlf.gradingscale2.entities.features.export.GradesCsvExport
import de.felixlf.gradingscale2.entities.features.export.GradesCsvLine
import de.felixlf.gradingscale2.entities.features.export.GradesCsvLines
import de.felixlf.gradingscale2.entities.features.export.GradesCsvTexts
import de.felixlf.gradingscale2.entities.features.export.isoDate
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlin.time.Clock

internal class ExportGradesAsCsvUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
    private val rubricRepository: RubricRepository,
    private val gradeScaleRepository: GradeScaleRepository,
    private val criterionGradeRepository: CriterionGradeRepository,
    private val dispatcherProvider: DispatcherProvider,
) : ExportGradesAsCsvUseCase {
    override suspend fun invoke(texts: GradesCsvTexts, dialect: CsvDialect): Either<DataExportError, GradesCsvExport> =
        withContext(dispatcherProvider.io) {
            either { export(readLines(), texts, dialect) }
        }

    private suspend fun Raise<DataExportError>.readLines(): List<GradesCsvLine> {
        val evaluations = read(evaluationRepository.getAllEvaluations())
        return GradesCsvLines.of(
            evaluations = evaluations,
            rubrics = read(rubricRepository.rubrics),
            gradeScales = read(gradeScaleRepository.gradeScales),
            grades = read(criterionGradeRepository.getGradesForEvaluations(evaluations.map { it.id })),
        )
    }

    /** A read which gives nothing in time fails the export: it is never taken for an empty list. */
    private suspend fun <T> Raise<DataExportError>.read(source: Flow<T>): T =
        ensureNotNull(ReadCap.firstOf(source)) { DataExportError.ReadFailed }

    private fun export(lines: List<GradesCsvLine>, texts: GradesCsvTexts, dialect: CsvDialect): GradesCsvExport {
        val cells = GradesCsvCells(texts)
        val file = ExportFile(
            name = "gradingscale-grades-${Clock.System.now().toString().isoDate()}.csv",
            mimeType = "text/csv",
            content = CsvWriter.write(listOf(cells.header()) + lines.map(cells::row), dialect),
        )
        return GradesCsvExport(
            file = file,
            rowCount = lines.size,
            notCalculatedCount = lines.count { it.result == null },
            unreadableCount = lines.count { it.status is StudentGradingStatus.Unreadable },
        )
    }
}
