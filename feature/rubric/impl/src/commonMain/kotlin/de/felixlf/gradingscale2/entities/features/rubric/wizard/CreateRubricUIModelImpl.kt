package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_draft_saved_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_save_failed_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_saved_snackbar
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertRubricUseCase
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/**
 * Pure-Kotlin UIModel (WeightsEditorUIModelImpl pattern: injected scope, no Molecule). The scale source is a
 * stateIn(WhileSubscribed(5_000)) flow shared with uiState, so sendCommand can resolve the effective scale synchronously
 * while the screen is subscribed. Snackbars use the app-lived ShowSnackbarUseCase and are started before the closing
 * event, because the route then removes the wizard entry and cancels this scope.
 */
internal class CreateRubricUIModelImpl(
    override val scope: CoroutineScope,
    getAllGradeScales: GetAllGradeScalesUseCase,
    getLastSelectedGradeScaleId: GetLastSelectedGradeScaleIdUseCase,
    private val upsertRubric: UpsertRubricUseCase,
    private val showSnackbar: ShowSnackbarUseCase,
    /** Part of the constructor because the first uiState, which the text fields start from, is built here. */
    restored: WizardSnapshot?,
) : CreateRubricUIModel {
    override val events: Channel<CreateRubricUIEvent> = Channel(Channel.BUFFERED)

    private val session = MutableStateFlow(CreateRubricSession.from(restored))

    private val scaleSource: StateFlow<GradeScaleSource?> = combine(
        getAllGradeScales(),
        flow { emit(getLastSelectedGradeScaleId()) },
        ::GradeScaleSource,
    ).onEach { source ->
        accept(CreateRubricSessionReducer.reduceScales(session.value, source))
    }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initialValue = null)

    override val uiState: StateFlow<CreateRubricUIState> = combine(session, scaleSource) { currentSession, source ->
        CreateRubricUIStateBuilder.build(currentSession, source?.scales, source?.lastSelectedId)
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CreateRubricUIStateBuilder.build(session.value, scales = null, lastSelectedId = null),
    )

    override fun snapshot(): WizardSnapshot? = session.value.toSnapshot()

    override fun sendCommand(command: CreateRubricCommand) {
        val source = scaleSource.value
        val scales = source?.scales ?: persistentListOf()
        val current = session.value
        val effectiveScale = GradeScaleResolver.resolve(scales, current.ownScaleId, current.fixedScale, source?.lastSelectedId)
        accept(CreateRubricSessionReducer.reduce(current, command, scales, effectiveScale))
    }

    private fun accept(result: ReduceResult) {
        session.value = result.session
        when (val effect = result.effect) {
            is WizardEffect.Save -> save(effect.gradeScale, effect.isDraft)
            is WizardEffect.FocusDescriptor -> events.trySend(CreateRubricUIEvent.FocusDescriptor(effect.cell))
            is WizardEffect.AnnounceDescriptors -> events.trySend(CreateRubricUIEvent.DescriptorsMoved(effect.outcome))
            WizardEffect.Close -> finish(CreateRubricUIEvent.Closed)
            null -> Unit
        }
    }

    private fun save(gradeScale: GradeScale, isDraft: Boolean) {
        scope.launch {
            val rubric = session.value.draft.toRubricForSave(gradeScale, isDraft)
            upsertRubric(rubric, isDraft).fold(
                ifEmpty = {
                    session.update { it.copy(isSaving = false) }
                    launchSnackbar(Res.string.rubric_wizard_save_failed_snackbar)
                },
                ifSome = { rubricId ->
                    if (isDraft) {
                        launchSnackbar(Res.string.rubric_wizard_draft_saved_snackbar)
                        finish(CreateRubricUIEvent.Closed)
                    } else {
                        launchSnackbar(Res.string.rubric_wizard_saved_snackbar)
                        finish(CreateRubricUIEvent.RubricSaved(rubricId))
                    }
                },
            )
        }
    }

    private fun finish(closingEvent: CreateRubricUIEvent) {
        session.update { it.copy(isFinished = true) }
        events.trySend(closingEvent)
    }

    /** UNDISPATCHED: the use case hands the message to its app-lived scope before this call returns. */
    private fun launchSnackbar(message: StringResource) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            showSnackbar(message = message, actionLabel = null, duration = ShowSnackbarUseCase.SnackbarDuration.Short)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
