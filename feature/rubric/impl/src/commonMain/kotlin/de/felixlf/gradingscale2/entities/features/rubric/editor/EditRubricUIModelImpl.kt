package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_duplicate_failed_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_duplicated_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_save_failed_snackbar
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CanRestoreDeletedScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CombineWithStoredRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DuplicateRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetCriteriaGradeCountUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUsageUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RestoreDeletedScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.SaveEditedRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.GetSyncWordUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource

/**
 * Pure-Kotlin editor UIModel (wizard pattern: injected scope, no Molecule). The working copy is seeded once from the
 * database and never replaced by later emissions (echoes of our own saves would revert newer typing); what another device
 * changed is merged into it by [OtherDeviceIntake]. Scales and usage
 * are stateIn flows shared with uiState, so sendCommand reads them synchronously instead of the lagging uiState.
 * Snackbars go through the app-lived ShowSnackbarUseCase and start before any navigation event.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class EditRubricUIModelImpl(
    override val scope: CoroutineScope,
    private val getRubric: GetRubricUseCase,
    getAllGradeScales: GetAllGradeScalesUseCase,
    private val getRubricUsage: GetRubricUsageUseCase,
    private val getCriteriaGradeCount: GetCriteriaGradeCountUseCase,
    saveEditedRubric: SaveEditedRubricUseCase,
    private val duplicateRubric: DuplicateRubricUseCase,
    deleteRubric: DeleteRubricUseCase,
    private val canRestoreDeletedScale: CanRestoreDeletedScaleUseCase,
    private val restoreDeletedScale: RestoreDeletedScaleUseCase,
    combineWithStoredRubric: CombineWithStoredRubricUseCase,
    editorSync: EditorSync,
    private val showSnackbar: ShowSnackbarUseCase,
    getSyncWord: GetSyncWordUseCase,
) : EditRubricUIModel {
    override val events: Channel<EditRubricUIEvent> = Channel(Channel.BUFFERED)

    private val loadState = MutableStateFlow<EditorLoad>(EditorLoad.Loading)
    private var requestedRubricId: String? = null
    private val writer = EditedRubricWriter(
        saveEditedRubric = saveEditedRubric,
        onSaved = { updateSession { it.copy(leaveFailed = false) } },
        onFirstFailure = { launchSnackbar(Res.string.rubric_editor_save_failed_snackbar) },
    )
    private val saver = RubricAutoSaver(scope, SAVE_DEBOUNCE_MILLIS, writer::write)
    private val deletion = EditedRubricDeletion(deleteRubric, saver, showMessage = { launchSnackbar(it) }, send = events::send)

    private val scales: StateFlow<ImmutableList<GradeScale>?> = getAllGradeScales()
        .onEach(::onScales)
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initialValue = null)

    private val intake = OtherDeviceIntake(
        scope = scope,
        sync = editorSync,
        combineWithStored = combineWithStoredRubric,
        saver = saver,
        writer = writer,
        loadState = loadState,
        currentScales = { scales.value },
        // Other levels can come from another scale, or from one that is gone here.
        onTakenIn = { scales.value?.let(::onScales) },
        onNote = { events.trySend(EditRubricUIEvent.OtherDeviceChanged(it)) },
    )

    private val loadedRubricId: Flow<String?> = loadState.map { (it as? EditorLoad.Loaded)?.rubricId }.distinctUntilChanged()

    private val usageInputs: StateFlow<UsageInputs> = loadedRubricId
        .flatMapLatest { rubricId -> rubricId?.let(::usageInputsOf) ?: flowOf(UsageInputs.Unknown) }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initialValue = UsageInputs.Unknown)

    /** False until known: the editor never waits for it. */
    private val isScaleRestorable: StateFlow<Boolean> = loadedRubricId
        .flatMapLatest { rubricId -> rubricId?.let { canRestoreDeletedScale(it) } ?: flowOf(false) }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initialValue = false)

    override val uiState: StateFlow<EditRubricUIState> = combine(
        loadState,
        scales,
        usageInputs,
        saver.status,
        isScaleRestorable,
        EditRubricUIStateBuilder::build,
    )
        // The editor does not wait for the word.
        .combine(getSyncWord().onStart { emit(SyncWord.Unsaid) }) { state, syncWord -> state.copy(syncWord = syncWord) }
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = EditRubricUIStateBuilder.build(EditorLoad.Loading, null, UsageInputs.Unknown, SaveStatus.Saved),
        )

    override fun sendCommand(command: EditRubricCommand) {
        if (command is EditRubricCommand.Load) return load(command.rubricId)
        if (command is EditRubricCommand.ConfirmNote) return confirm(command.note)
        val loaded = loadState.value as? EditorLoad.Loaded
        if (loaded == null) {
            // Missing or still loading: nothing to flush, and the always-on back handler must never trap the teacher.
            if (command == EditRubricCommand.Back) events.trySend(EditRubricUIEvent.Closed)
            return
        }
        // Also while busy: the look then waits until that is over.
        if (command == EditRubricCommand.Shown) intake.check()
        val context = EditContext(scales = scales.value ?: persistentListOf(), usage = usageInputs.value.usage)
        val result = EditRubricSessionReducer.reduce(loaded.session, command, context)
        val isTyping = command is EditRubricCommand.Typing
        intake.draftChanged(before = loaded.session.draft, after = result.session.draft, isTyping = isTyping, scales = scales.value)
        loadState.value = loaded.copy(session = result.session)
        result.effects.forEach { effect -> run(effect, loaded.rubricId, scales.value) }
    }

    private fun load(rubricId: String) {
        if (requestedRubricId == rubricId) return
        requestedRubricId = rubricId
        intake.start(rubricId)
        scope.launch {
            val stored = getRubric(rubricId).first()
            stored?.let(writer::opened)
            loadState.value = stored
                ?.let { EditorLoad.Loaded(rubricId, EditRubricSession(RubricDraft.fromRubric(it))) }
                ?: EditorLoad.Missing(rubricId)
            scales.value?.let(::onScales)
        }
    }

    /** Not cancelled when the editor closes right after the tap. */
    private fun confirm(note: OtherDeviceNote) {
        scope.launch { withContext(NonCancellable) { intake.confirm(note) } }
    }

    /** Saves with [emitted], because `scales` still has the list before it: there a deleted scale would look alive. */
    private fun onScales(emitted: ImmutableList<GradeScale>) {
        val loaded = loadState.value as? EditorLoad.Loaded ?: return
        val result = EditRubricSessionReducer.reduceScales(loaded.session, emitted)
        intake.draftChanged(before = loaded.session.draft, after = result.session.draft, isTyping = false, scales = emitted)
        loadState.value = loaded.copy(session = result.session)
        result.effects.forEach { effect -> run(effect, loaded.rubricId, emitted) }
    }

    private fun usageInputsOf(rubricId: String): Flow<UsageInputs> = combine(
        getRubricUsage(rubricId),
        DeleteImpactsSource.observe(getRubric(rubricId), getRubricUsage(rubricId), getCriteriaGradeCount),
        ::UsageInputs,
    )

    private fun run(effect: EditorEffect, rubricId: String, currentScales: ImmutableList<GradeScale>?) {
        when (effect) {
            EditorEffect.Save -> currentDraft()?.let { saver.submit(EditorSaveMapping.rubricForSave(it, currentScales)) }
            EditorEffect.SaveNow -> scope.launch { saver.flush() }
            is EditorEffect.AnnounceScaleChange -> events.trySend(
                EditRubricUIEvent.ScaleChanged(effect.gradeScaleName, effect.previousGradeScaleId, effect.outcome),
            )
            is EditorEffect.Duplicate -> scope.launch { duplicate(rubricId, effect.copyName) }
            is EditorEffect.RestoreScale -> scope.launch { restoreScale(rubricId, effect.fallbackName) }
            EditorEffect.OpenNewEvaluation -> scope.launch { flushThen(EditRubricUIEvent.OpenNewEvaluation, staysBusy = false) }
            EditorEffect.OpenShare -> scope.launch { flushThen(EditRubricUIEvent.OpenShare, staysBusy = false) }
            EditorEffect.DeleteRubric -> scope.launch {
                if (!deletion.run(rubricId)) updateSession { it.copy(isBusy = false) }
            }
            EditorEffect.Leave -> scope.launch { flushThen(EditRubricUIEvent.Closed, staysBusy = true) }
            EditorEffect.Close -> events.trySend(EditRubricUIEvent.Closed)
        }
    }

    /**
     * Back (staysBusy: the entry is leaving), Use for evaluation and Share. A failed flush keeps the teacher here; after a
     * failed Back the next Back closes without another attempt (leaveFailed), unless an edit happened in between.
     */
    private suspend fun flushThen(event: EditRubricUIEvent, staysBusy: Boolean) {
        val flushed = writer.reportingFailureItself { saver.flush() }
        if (flushed) {
            events.send(event)
            if (!staysBusy) updateSession { it.copy(isBusy = false) }
        } else {
            launchSnackbar(Res.string.rubric_editor_save_failed_snackbar)
            updateSession { it.copy(isBusy = false, leaveFailed = staysBusy || it.leaveFailed) }
        }
    }

    /** isBusy resets after the navigation event too, so a navigation that did not happen never leaves the editor stuck. */
    private suspend fun duplicate(rubricId: String, copyName: String) {
        val flushed = writer.reportingFailureItself { saver.flush() }
        val copy = if (flushed) duplicateRubric(rubricId, copyName).getOrNull() else null
        if (copy != null) {
            launchSnackbar(Res.string.rubric_editor_duplicated_snackbar)
            events.send(EditRubricUIEvent.OpenRubric(copy.id))
        } else {
            launchSnackbar(Res.string.rubric_editor_duplicate_failed_snackbar)
        }
        updateSession { it.copy(isBusy = false) }
    }

    /**
     * The new scale arrives through `scales` like any other, which unlocks the open editor. The rubric is saved first, because
     * the use case reads the stored one.
     */
    private suspend fun restoreScale(rubricId: String, fallbackName: String) {
        val message = if (writer.reportingFailureItself { saver.flush() }) {
            RestoreScaleMessages.of(restoreDeletedScale(rubricId, fallbackName))
        } else {
            Res.string.rubric_editor_save_failed_snackbar
        }
        // Long: "check the limits" is the only warning the teacher gets.
        launchSnackbar(message, duration = ShowSnackbarUseCase.SnackbarDuration.Long)
        updateSession { it.copy(isBusy = false) }
    }

    private fun currentDraft(): RubricDraft? = (loadState.value as? EditorLoad.Loaded)?.session?.draft

    private fun updateSession(transform: (EditRubricSession) -> EditRubricSession) {
        loadState.update { load -> (load as? EditorLoad.Loaded)?.let { it.copy(session = transform(it.session)) } ?: load }
    }

    /** UNDISPATCHED: the use case hands the message to its app-lived scope before this call returns. */
    private fun launchSnackbar(
        message: StringResource,
        duration: ShowSnackbarUseCase.SnackbarDuration = ShowSnackbarUseCase.SnackbarDuration.Short,
    ) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            showSnackbar(message = message, actionLabel = null, duration = duration)
        }
    }

    companion object {
        /** One write per pause in typing: each write re-syncs the whole aggregate (criteria, levels, descriptors). */
        const val SAVE_DEBOUNCE_MILLIS: Long = 500L
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
