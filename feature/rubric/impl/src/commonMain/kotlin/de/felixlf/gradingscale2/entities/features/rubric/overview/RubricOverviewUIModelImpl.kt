package de.felixlf.gradingscale2.entities.features.rubric.overview

import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** flatMapLatest on the requested id, so a second Load (route reuse) switches cleanly. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class RubricOverviewUIModelImpl(
    override val scope: CoroutineScope,
    private val getRubric: GetRubricUseCase,
    private val getGradeScaleById: GetGradeScaleByIdUseCase,
) : RubricOverviewUIModel {
    private val rubricId = MutableStateFlow<String?>(null)

    override val uiState: StateFlow<RubricOverviewUIState> = rubricId
        .filterNotNull()
        .flatMapLatest(::overviewOf)
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), RubricOverviewUIState.Loading)

    override fun sendCommand(command: RubricOverviewCommand) {
        when (command) {
            is RubricOverviewCommand.Load -> rubricId.value = command.rubricId
        }
    }

    private fun overviewOf(id: String): Flow<RubricOverviewUIState> = getRubric(id).flatMapLatest { rubric ->
        if (rubric == null) {
            flowOf(RubricOverviewUIState(isLoading = false, rubric = null, gradeScale = null))
        } else {
            getGradeScaleById(rubric.gradeScaleId).map { scale ->
                RubricOverviewUIState(isLoading = false, rubric = rubric, gradeScale = scale)
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
