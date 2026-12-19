package de.felixlf.gradingscale2.entities.features.rubric.list

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUseCase
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Splits the stored rubrics by isDraft, keeping the repository order. */
internal class RubricListUIModelImpl(
    override val scope: CoroutineScope,
    getRubrics: GetRubricsUseCase,
) : RubricListUIModel {
    override val uiState: StateFlow<RubricListUIState> = getRubrics()
        .map { rubrics ->
            val (drafts, finished) = rubrics.partition { it.isDraft }
            RubricListUIState(
                isLoading = false,
                drafts = drafts.map(::itemOf).toImmutableList(),
                rubrics = finished.map(::itemOf).toImmutableList(),
            )
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), RubricListUIState.Loading)

    override fun sendCommand(command: Nothing) = Unit

    private fun itemOf(rubric: Rubric) = RubricListItem(id = rubric.id, name = rubric.name, subject = rubric.subject)

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
