package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharingRules
import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetAcceptedSharingRulesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedItemUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Searching and previewing shared items. An answer for something which is no longer wanted is cancelled. No item opens
 * before the sharing rules are accepted, and what the teacher has hidden or blocked shows nowhere (#298).
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SharedImportUIModel(
    override val scope: CoroutineScope,
    catalog: SharedCatalog,
    importSharedItem: ImportSharedItemUseCase,
    getImportedItems: GetImportedItemsUseCase,
    getAllGradeScales: GetAllGradeScalesUseCase,
    private val getAcceptedSharingRules: GetAcceptedSharingRulesUseCase,
    private val moderation: SharedModeration,
) : UIModelWithEvents<SharedImportUIState, SharedImportCommand, SharedImportEvent> {
    private val search = MutableStateFlow<SharedSearch?>(null)
    private val opened = MutableStateFlow<SharedOpening?>(null)
    private val query = MutableStateFlow("")
    private val showsDescriptors = MutableStateFlow(false)
    private val awaitingRules = MutableStateFlow<ShareId?>(null)
    private var opening: Job? = null
    private val reader = SharedReader(catalog)
    private val importer = SharedImporter(scope, importSharedItem)

    override val events: Channel<SharedImportEvent> = Channel(Channel.BUFFERED)

    private val ownItems: Flow<OwnItems?> =
        combine(getImportedItems(), getAllGradeScales()) { imported, scales -> OwnItems(imported, scales) }
            .map<OwnItems, OwnItems?> { it }
            .onStart { emit(null) }

    // Lazily: a stop while the app is in the background would ask the server again, and show an error if it is offline.
    override val uiState: StateFlow<SharedImportUIState> = combine(
        search.flatMapLatest(reader::list),
        combine(opened.flatMapLatest(reader::preview), ownItems, importer.progress, SharedStateBuilder::withCopy),
        combine(query, showsDescriptors, awaitingRules, ::SharedScreenInput),
        moderation.lists,
        SharedStateBuilder::build,
    ).stateIn(scope, SharingStarted.Lazily, SharedImportUIState())

    override fun sendCommand(command: SharedImportCommand) {
        when (command) {
            is SharedImportCommand.Show -> show(command)
            is SharedImportCommand.Search -> query.value = command.query
            SharedImportCommand.RetryList -> search.update { it?.copy(attempt = it.attempt + 1) }
            is SharedImportCommand.Open -> openOnceAccepted(command.id)
            SharedImportCommand.RulesAccepted -> awaitingRules.getAndUpdate { null }?.let(::open)
            SharedImportCommand.RulesDismissed -> awaitingRules.value = null
            SharedImportCommand.RetryPreview -> opened.update { it?.copy(attempt = it.attempt + 1) }
            SharedImportCommand.OpenDescriptors -> showsDescriptors.value = true
            is SharedImportCommand.Import -> import(command.countryName)
            SharedImportCommand.Hide -> moderate(moderation::hide)
            SharedImportCommand.Block -> moderate(moderation::block)
            SharedImportCommand.HiddenAndBlockedOpened -> moderation.forgetFailure()
            is SharedImportCommand.ShowAgain -> scope.launch { moderation.show(command.id) }
            is SharedImportCommand.Unblock -> scope.launch { moderation.unblock(command.code) }
            SharedImportCommand.Close -> close()
        }
    }

    private fun show(command: SharedImportCommand.Show) {
        val current = search.value
        if (current != null && current.type == command.type && current.country == command.country) return
        forgetWaiting()
        opened.value = null
        showsDescriptors.value = false
        search.value = SharedSearch(command.type, command.country)
    }

    private fun openOnceAccepted(id: ShareId) {
        forgetWaiting()
        opening = scope.launch {
            if (SharingRules.isAccepted(getAcceptedSharingRules().first())) open(id) else awaitingRules.value = id
        }
    }

    /** A tap which has not opened anything yet counts no longer. */
    private fun forgetWaiting() {
        opening?.cancel()
        awaitingRules.value = null
    }

    private fun open(id: ShareId) {
        showsDescriptors.value = false
        importer.forgetFailure()
        opened.update { if (it?.id == id) it else SharedOpening(id) }
    }

    private fun close() {
        if (showsDescriptors.value) showsDescriptors.value = false else opened.value = null
    }

    /** The preview is closed for good, or "Undo" would open it again. */
    private fun moderate(act: suspend (SharedPreviewState.Shown) -> Boolean) {
        val shown = uiState.value.preview as? SharedPreviewState.Shown ?: return
        scope.launch {
            if (act(shown)) opened.update { if (it?.id == shown.id) null else it }
        }
    }

    private fun import(countryName: String) {
        val id = opened.value?.id ?: return
        importer.import(id, countryName) { item ->
            // Left meanwhile: the copy is stored, but the app must not jump away from where the teacher went.
            if (opened.value?.id != id) return@import
            opened.value = null
            events.send(SharedImportEvent.Imported(item))
        }
    }
}
