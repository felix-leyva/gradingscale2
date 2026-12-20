package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One flow from the stored evaluation; the requested ids live in a StateFlow, so an equal Load never re-subscribes. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class GradeStudentUIModelImpl(
    override val scope: CoroutineScope,
    private val getEvaluation: GetEvaluationUseCase,
) : GradeStudentUIModel {
    private val request = MutableStateFlow<GradeStudentCommand.Load?>(null)

    override val uiState: StateFlow<GradeStudentUIState> = request
        .filterNotNull()
        .flatMapLatest { load -> getEvaluation(load.evaluationId).map { stateOf(it, load.studentId) } }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), GradeStudentUIState.Loading)

    override fun sendCommand(command: GradeStudentCommand) {
        when (command) {
            is GradeStudentCommand.Load -> request.value = command
        }
    }

    private fun stateOf(evaluation: Evaluation?, studentId: String): GradeStudentUIState = if (evaluation == null) {
        GradeStudentUIState(isLoading = false, isMissing = true)
    } else {
        GradeStudentUIState(
            isLoading = false,
            evaluationName = evaluation.name,
            studentName = evaluation.students.firstOrNull { it.id == studentId }?.name,
        )
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
