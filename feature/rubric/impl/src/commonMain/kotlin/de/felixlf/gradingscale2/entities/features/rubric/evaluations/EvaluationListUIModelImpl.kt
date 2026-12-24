package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.features.rubric.editor.EvaluationBlockerRule
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationProgress
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationSelection
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationProgressUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUseCase
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Pure-Kotlin list UIModel (injected scope, no Molecule). Grouping and sorting run on [backgroundDispatcher], because
 * every written grade builds the whole list again. [save] is called at every change: a screen that is hidden behind
 * another tab or part is not asked for its state any more.
 */
internal class EvaluationListUIModelImpl(
    override val scope: CoroutineScope,
    backgroundDispatcher: CoroutineDispatcher,
    getEvaluationProgress: GetEvaluationProgressUseCase,
    getRubrics: GetRubricsUseCase,
    getAllGradeScales: GetAllGradeScalesUseCase,
    restored: SavedEvaluationFilter,
    private val save: (SavedEvaluationFilter) -> Unit,
) : EvaluationListUIModel {
    private val chosenFilter = MutableStateFlow(restored.filter)

    /** Null until anything is known: nothing in the first list is new. Kept while hidden, so it sees what came meanwhile. */
    private val knownIds = MutableStateFlow(restored.knownIds)

    /** Distinct, because every text typed in the editor emits all rubrics. */
    private val hasUsableRubric: Flow<Boolean> = combine(getRubrics(), getAllGradeScales()) { rubrics, gradeScales ->
        rubrics.any { EvaluationBlockerRule.isUsable(it, gradeScales) }
    }.distinctUntilChanged()

    override val uiState: StateFlow<EvaluationListUIState> =
        combine(getEvaluationProgress(EvaluationSelection.All), hasUsableRubric, chosenFilter, ::stateOf)
            .flowOn(backgroundDispatcher)
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), EvaluationListUIState.Loading)

    override fun sendCommand(command: EvaluationListCommand) {
        when (command) {
            is EvaluationListCommand.ChooseFilter -> {
                chosenFilter.value = command.filter
                saveState()
            }
        }
    }

    private fun stateOf(
        progress: ImmutableList<EvaluationProgress>,
        hasUsableRubric: Boolean,
        chosen: EvaluationFilter,
    ): EvaluationListUIState {
        val known = knownIds.getAndUpdate { progress.map { it.evaluation.id }.toSet() }
        val filter = EvaluationListBuilder.filterShowing(unknownOnes(progress, known), progress, chosen)
        // Compared first, so a tap in between wins.
        if (filter != chosen) chosenFilter.compareAndSet(expect = chosen, update = filter)
        val mustRememberIds = filter != EvaluationFilter.All && known != knownIds.value
        // On the scope of the taps, which save too, and with the values of then.
        if (filter != chosen || mustRememberIds) scope.launch { saveState() }
        return EvaluationListBuilder.build(progress, filter, hasUsableRubric)
    }

    /** The teacher must see what was just created, also when that was in another part of the app. */
    private fun unknownOnes(progress: ImmutableList<EvaluationProgress>, known: Set<String>?): List<EvaluationProgress> =
        if (known == null) emptyList() else progress.filter { it.evaluation.id !in known }

    /**
     * Also a filter that the list changed itself: else it would jump back to a class the teacher left long ago, as soon
     * as that class has an evaluation again.
     */
    private fun saveState() {
        val filter = chosenFilter.value
        save(SavedEvaluationFilter(filter, knownIds.value.takeIf { filter != EvaluationFilter.All }))
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
