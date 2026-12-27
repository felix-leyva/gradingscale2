package de.felixlf.gradingscale2.entities.features.rubric.list

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** Splits the stored rubrics by isDraft, keeping the repository order. */
internal class RubricListUIModelImpl(
    override val scope: CoroutineScope,
    getRubrics: GetRubricsUseCase,
    getImportedItems: GetImportedItemsUseCase,
) : RubricListUIModel {
    override val uiState: StateFlow<RubricListUIState> =
        combine(getRubrics(), getImportedItems().onStart { emit(persistentListOf()) }) { rubrics, imported ->
            val origins = imported.filter { it.type == SharedType.Rubrics }.associateBy { it.itemId }
            val (drafts, finished) = rubrics.partition { it.isDraft }
            RubricListUIState(
                isLoading = false,
                drafts = drafts.map { itemOf(it, origins[it.id]) }.toImmutableList(),
                rubrics = finished.map { itemOf(it, origins[it.id]) }.toImmutableList(),
            )
        }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), RubricListUIState.Loading)

    override fun sendCommand(command: Nothing) = Unit

    private fun itemOf(rubric: Rubric, origin: ImportedItem?) =
        RubricListItem(id = rubric.id, name = rubric.name, subject = rubric.subject, importedFrom = origin)

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
