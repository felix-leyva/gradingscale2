package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.features.export.EvaluationGradesBuilder
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

internal class GetEvaluationGradesUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
    private val rubricRepository: RubricRepository,
    private val gradeScaleRepository: GradeScaleRepository,
    private val criterionGradeRepository: CriterionGradeRepository,
    private val dispatcherProvider: DispatcherProvider,
) : GetEvaluationGradesUseCase {
    override suspend fun invoke(evaluationIds: ImmutableList<String>): Either<DataExportError, ImmutableList<EvaluationGrades>> =
        withContext(dispatcherProvider.io) { either { readGrades(evaluationIds.toSet()) } }

    private suspend fun Raise<DataExportError>.readGrades(evaluationIds: Set<String>): ImmutableList<EvaluationGrades> {
        val evaluations = read(evaluationRepository.getAllEvaluations()).filter { it.id in evaluationIds }
        val rubrics = read(rubricRepository.rubrics).associateBy { it.id }
        val gradeScales = read(gradeScaleRepository.gradeScales).associateBy { it.id }
        val grades = read(criterionGradeRepository.getGradesForEvaluations(evaluations.map { it.id })).groupBy { it.evaluationId }
        return evaluations.map { evaluation ->
            val rubric = rubrics[evaluation.rubricId]
            EvaluationGradesBuilder.build(
                evaluation = evaluation,
                rubric = rubric,
                gradeScale = gradeScales[rubric?.gradeScaleId],
                grades = grades[evaluation.id].orEmpty().toImmutableList(),
            )
        }.toImmutableList()
    }

    private suspend fun <T> Raise<DataExportError>.read(source: Flow<T>): T =
        ensureNotNull(ReadCap.firstOf(source)) { DataExportError.ReadFailed }
}
