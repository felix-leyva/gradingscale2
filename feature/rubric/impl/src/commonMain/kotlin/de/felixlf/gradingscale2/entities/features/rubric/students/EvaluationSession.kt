package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_save_failed
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EditEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import kotlinx.coroutines.flow.first

/** Writer and removal flow of one loaded evaluation; created once per Load, as the writer's lock is per evaluation. */
internal class EvaluationSession(
    evaluationId: String,
    editEvaluation: EditEvaluationUseCase,
    deleteEvaluation: DeleteEvaluationUseCase,
    getEvaluationResults: GetEvaluationResultsUseCase,
    snackbars: EvaluationSnackbars,
    requestConfirmation: (studentId: String) -> Unit,
) {
    val writer = EvaluationWriter(evaluationId, editEvaluation, deleteEvaluation) {
        snackbars.show(Res.string.rubric_evaluation_save_failed)
    }
    val removal = StudentRemoval(
        writer = writer,
        freshResults = { getEvaluationResults(evaluationId).first() },
        showUndo = snackbars::showUndo,
        requestConfirmation = requestConfirmation,
    )
}
