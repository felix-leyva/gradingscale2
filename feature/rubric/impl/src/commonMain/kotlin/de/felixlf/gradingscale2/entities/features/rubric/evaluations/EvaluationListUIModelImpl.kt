package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationProgress
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationSelection
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationProgressUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/**
 * Pure-Kotlin list UIModel (injected scope, no Molecule). Grouping and sorting run on [backgroundDispatcher], because
 * every written grade builds the whole list again. [saveFilter] is called with the tap: a screen that is hidden behind
 * another tab is not asked for its state any more.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class EvaluationListUIModelImpl(
    override val scope: CoroutineScope,
    backgroundDispatcher: CoroutineDispatcher,
    private val getRubric: GetRubricUseCase,
    private val getEvaluationProgress: GetEvaluationProgressUseCase,
    restoredFilter: EvaluationFilter,
    private val saveFilter: (EvaluationFilter) -> Unit,
) : EvaluationListUIModel {
    private val rubricId = MutableStateFlow<String?>(null)
    private val chosenFilter = MutableStateFlow(restoredFilter)

    override val uiState: StateFlow<EvaluationListUIState> = rubricId
        .filterNotNull()
        .flatMapLatest { id ->
            combine(getRubric(id), getEvaluationProgress(EvaluationSelection.OfRubric(id)), chosenFilter, ::stateOf)
        }
        .flowOn(backgroundDispatcher)
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), EvaluationListUIState.Loading)

    override fun sendCommand(command: EvaluationListCommand) {
        when (command) {
            is EvaluationListCommand.Load -> rubricId.value = command.rubricId
            is EvaluationListCommand.ChooseFilter -> {
                chosenFilter.value = command.filter
                saveFilter(command.filter)
            }
        }
    }

    private fun stateOf(rubric: Rubric?, progress: ImmutableList<EvaluationProgress>, filter: EvaluationFilter): EvaluationListUIState {
        if (rubric == null) return EvaluationListUIState(isLoading = false, isMissing = true)
        forgetUnusableFilter(progress, filter)
        return EvaluationListBuilder.build(rubric.name, progress, filter)
    }

    /**
     * Else the list would jump back to a class the teacher left long ago, as soon as that class has an evaluation again.
     * Compared first, so a tap in between wins.
     */
    private fun forgetUnusableFilter(progress: ImmutableList<EvaluationProgress>, filter: EvaluationFilter) {
        chosenFilter.compareAndSet(expect = filter, update = EvaluationListBuilder.usableFilter(progress, filter))
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
