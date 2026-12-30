package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharedEntry
import de.felixlf.gradingscale2.entities.sharing.SharingRules
import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetAcceptedSharingRulesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedItemUseCase
import kotlinx.collections.immutable.ImmutableList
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Searching and previewing shared items. Lists are kept per type and country while the model lives, so switching parts
 * does not ask again; an answer for something which is no longer wanted is cancelled. No item opens before the sharing
 * rules are accepted (#298).
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SharedImportUIModel(
    override val scope: CoroutineScope,
    private val catalog: SharedCatalog,
    importSharedItem: ImportSharedItemUseCase,
    getImportedItems: GetImportedItemsUseCase,
    getAllGradeScales: GetAllGradeScalesUseCase,
    private val getAcceptedSharingRules: GetAcceptedSharingRulesUseCase,
) : UIModelWithEvents<SharedImportUIState, SharedImportCommand, SharedImportEvent> {
    private val search = MutableStateFlow<SharedSearch?>(null)
    private val opened = MutableStateFlow<SharedOpening?>(null)
    private val query = MutableStateFlow("")
    private val showsDescriptors = MutableStateFlow(false)
    private val awaitingRules = MutableStateFlow<ShareId?>(null)
    private var opening: Job? = null
    private val lists = mutableMapOf<SharedSearch, ImmutableList<SharedEntry>>()
    private val importer = SharedImporter(scope, importSharedItem)

    override val events: Channel<SharedImportEvent> = Channel(Channel.BUFFERED)

    private val ownItems: Flow<OwnItems?> =
        combine(getImportedItems(), getAllGradeScales()) { imported, scales -> OwnItems(imported, scales) }
            .map<OwnItems, OwnItems?> { it }
            .onStart { emit(null) }

    // Lazily: a stop while the app is in the background would ask the server again, and show an error if it is offline.
    override val uiState: StateFlow<SharedImportUIState> = combine(
        search.flatMapLatest { wanted -> listStateOf(wanted).map { SharedListing(wanted, it) } },
        combine(opened.flatMapLatest(::previewOf), ownItems, importer.progress, ::withCopy),
        query,
        showsDescriptors,
        awaitingRules,
    ) { listing, preview, typed, descriptors, awaiting ->
        val list = listing.state
        SharedImportUIState(
            search = listing.search,
            query = typed,
            list = if (list is SharedListState.Results) SharedListState.Results(list.entries.matching(typed)) else list,
            preview = if (preview is SharedPreviewState.Shown) preview.copy(showsDescriptors = descriptors) else preview,
            awaitingRules = awaiting,
        )
    }.stateIn(scope, SharingStarted.Lazily, SharedImportUIState())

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

    private fun listStateOf(wanted: SharedSearch?): Flow<SharedListState> = flow {
        val country = wanted?.country
        if (country == null) {
            emit(SharedListState.NoCountry)
            return@flow
        }
        val key = wanted.copy(attempt = 0)
        lists[key]?.let { kept ->
            emit(SharedListState.Results(kept))
            return@flow
        }
        emit(SharedListState.Loading)
        emit(
            catalog.search(wanted.type, country).fold(
                { SharedListState.Failed(it) },
                { entries -> SharedListState.Results(entries.also { lists[key] = it }) },
            ),
        )
    }

    private fun previewOf(opening: SharedOpening?): Flow<FetchedPreview> = flow {
        if (opening == null) {
            emit(FetchedPreview(SharedPreviewState.None))
            return@flow
        }
        emit(FetchedPreview(SharedPreviewState.Loading(opening.id)))
        emit(
            catalog.item(opening.id).fold(
                { FetchedPreview(SharedPreviewState.Failed(opening.id, it)) },
                { FetchedPreview(SharedPreviewState.Shown(opening.id, it.toPreview()), it.content) },
            ),
        )
    }

    private fun withCopy(fetched: FetchedPreview, own: OwnItems?, progress: ImportProgress?): SharedPreviewState {
        val shown = fetched.state as? SharedPreviewState.Shown
        val content = fetched.content
        if (shown == null || content == null || own == null) return fetched.state
        return shown.copy(copy = SharedCopyStates.of(shown.id, content, own, progress))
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
