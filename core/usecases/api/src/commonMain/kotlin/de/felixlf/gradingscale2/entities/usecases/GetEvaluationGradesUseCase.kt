package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Either
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import kotlinx.collections.immutable.ImmutableList

/**
 * The stored results of some evaluations, read once, in the order in which evaluations are stored. An evaluation which is
 * gone is left out. A read which gives nothing in time is an error and never an empty list.
 */
fun interface GetEvaluationGradesUseCase {
    suspend operator fun invoke(evaluationIds: ImmutableList<String>): Either<DataExportError, ImmutableList<EvaluationGrades>>
}
