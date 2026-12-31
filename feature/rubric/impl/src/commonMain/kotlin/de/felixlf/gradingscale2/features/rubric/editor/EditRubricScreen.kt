package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.OnRouteHidden
import de.felixlf.gradingscale2.features.rubric.components.RouteRootFocus
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.rememberCriteriaTreeState
import de.felixlf.gradingscale2.features.rubric.components.rememberPendingUndos
import de.felixlf.gradingscale2.features.rubric.components.routeEscapeKey
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationOverlay
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Thin stateful route: ViewModel, uiState and the view-only state (open overlay; descriptor mode, descriptor editing on
 * desktop, the open descriptor and the "New evaluation" form survive rotation; the tree state is hoisted so collapsed
 * groups survive the mode toggle), then EditRubricEffects + EditRubricContent + EditRubricOverlays + EditorNewEvaluation.
 * The snackbar host is the app's single one (AC-1).
 */
@Composable
internal fun EditRubricScreen(
    rubricId: String,
    onBack: () -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    onStartGrading: (evaluationId: String, studentId: String?) -> Unit,
    newClassWindow: @Composable (onCreated: (classId: String) -> Unit, onDismiss: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    shareWindow: (@Composable (rubricId: String, onDismiss: () -> Unit) -> Unit)? = null,
    viewModel: EditRubricViewModel = koinViewModel(key = rubricId),
    newEvaluationViewModel: NewEvaluationViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layout = currentCriteriaTreeLayout()
    var overlay by remember { mutableStateOf<EditorOverlay?>(null) }
    var isDescriptorMode by rememberSaveable { mutableStateOf(false) }
    var isEditingDescriptors by rememberSaveable { mutableStateOf(false) }
    var evaluationOverlay by rememberSaveable { mutableStateOf<NewEvaluationOverlay?>(null) }
    var openCriterionId by rememberSaveable { mutableStateOf<String?>(null) }
    var isSharing by rememberSaveable { mutableStateOf(false) }
    val treeState = rememberCriteriaTreeState()
    val snackbarHostState = koinInject<SnackbarHostState>()
    val pendingUndos = rememberPendingUndos()
    val scaleSnackbar = rememberScaleUndoSnackbar(snackbarHostState, pendingUndos)
    val noteSnackbar = rememberOtherDeviceNoteSnackbar(snackbarHostState, pendingUndos) {
        viewModel.sendCommand(EditRubricCommand.ConfirmNote(it))
    }
    LaunchedEffect(rubricId) { viewModel.sendCommand(EditRubricCommand.Load(rubricId)) }
    // On return only a copy whose save failed meanwhile is still unsaved, and another device can have changed the rubric.
    OnRouteHidden(
        onHidden = { viewModel.sendCommand(EditRubricCommand.SaveNow) },
        onShown = { viewModel.sendCommand(EditRubricCommand.Shown) },
    )
    // The phone descriptor sheet does not exist on desktop: a resize closes it, so it never holds back or Esc there.
    LaunchedEffect(layout) { if (layout == CriteriaTreeLayout.Desktop) openCriterionId = null }

    // Every tree change (also the weights modal's Apply) ends the scale snackbar, as on the board.
    val onCommand: (EditRubricCommand) -> Unit = { command ->
        if (command is EditRubricCommand.UpdateCriteria) scaleSnackbar.clear()
        viewModel.sendCommand(command)
    }
    val hasOverlay = overlay != null || openCriterionId != null || evaluationOverlay != null || isSharing
    val resolveBack = { EditorBackResolver.resolve(hasOverlay, isDescriptorMode, layout) }
    val onBackAction: (EditorBackAction) -> Unit = { action ->
        when (action) {
            EditorBackAction.CloseOverlay -> {
                overlay = null
                openCriterionId = null
                evaluationOverlay = null
                isSharing = false
            }
            EditorBackAction.LeaveDescriptorMode -> isDescriptorMode = false
            EditorBackAction.SendBack -> viewModel.sendCommand(EditRubricCommand.Back)
        }
    }
    val openCriterion: (String?) -> Unit = { criterionId ->
        if (criterionId != null) scaleSnackbar.clear()
        openCriterionId = criterionId
    }
    // One Flow per ViewModel, so ObserveAsEvents does not restart on every recomposition (WeightsEditorModal pattern).
    val events = remember(viewModel) { viewModel.eventFlow() }
    EditRubricEffects(
        events,
        scaleSnackbar,
        noteSnackbar,
        pendingUndos,
        canUndoScaleChange = !uiState.isScaleLocked && uiState.gradeScales.any { it.id == pendingUndos.gradeScale?.previousGradeScaleId },
        viewModel::sendCommand,
        onBackAction,
        resolveBack,
        onBack,
        onOpenRubric,
        onOpenNewEvaluation = {
            // Its Undo would lie under the form.
            scaleSnackbar.clear()
            evaluationOverlay = evaluationOverlay ?: NewEvaluationOverlay.Form
        },
        onOpenShare = {
            scaleSnackbar.clear()
            isSharing = true
        },
        // The end of a deletion closes only its own window. A refusal has something to say, so it replaces any other.
        onDeletionWindowChange = { window ->
            if (window != null || overlay is EditorOverlay.DeleteRubric) overlay = window
        },
    )

    val copyName = copyNameOf(uiState.name)
    val callbacks = editorOverlayCallbacks(uiState, openOverlay = { overlay = it }).copy(
        onCommand = onCommand,
        // Labelled "Back to rubrics": leaves the editor also from descriptor mode (the toggle returns to criteria).
        onBack = dropUnlessResumed { viewModel.sendCommand(EditRubricCommand.Back) },
        onScalePickerChange = { open ->
            if (open) scaleSnackbar.clear()
            overlay = EditorOverlay.ScalePicker.takeIf { open }
        },
        onToggleDescriptorMode = { isDescriptorMode = !isDescriptorMode },
        onEditingDescriptorsChange = { isEditingDescriptors = it },
        onOpenDescriptors = openCriterion,
        onDuplicate = { viewModel.sendCommand(EditRubricCommand.Duplicate(copyName)) },
        onUseForEvaluation = { viewModel.sendCommand(EditRubricCommand.UseForEvaluation) },
        onShare = shareWindow?.let { { viewModel.sendCommand(EditRubricCommand.Share) } },
        onDeleteRubric = {
            scaleSnackbar.clear()
            overlay = EditorOverlay.DeleteRubric()
        },
    )
    val rootFocus = remember { FocusRequester() }
    var hasFocusWithin by remember { mutableStateOf(false) }
    RouteRootFocus(focusRequester = rootFocus, key = uiState.isLoading, hasFocusWithin = { hasFocusWithin })

    EditRubricContent(
        uiState = uiState,
        layout = layout,
        isDescriptorMode = isDescriptorMode,
        isEditingDescriptors = isEditingDescriptors,
        openCriterionId = openCriterionId,
        isScalePickerOpen = overlay == EditorOverlay.ScalePicker,
        canUseForEvaluation = uiState.canUseForEvaluation,
        callbacks = callbacks,
        snackbarHostState = snackbarHostState,
        treeState = treeState,
        modifier = modifier.routeEscapeKey(rootFocus, onFocusWithinChange = { hasFocusWithin = it }) { onBackAction(resolveBack()) },
    )
    EditRubricOverlays(
        overlay = overlay,
        openCriterionId = openCriterionId,
        uiState = uiState,
        layout = layout,
        onCommand = onCommand,
        onDismissOverlay = { overlay = null },
        onOpenCriterion = openCriterion,
    )
    EditorNewEvaluation(
        rubricId = rubricId,
        overlay = evaluationOverlay,
        layout = layout,
        onOverlayChange = { evaluationOverlay = it },
        onStartGrading = onStartGrading,
        newClassWindow = newClassWindow,
        viewModel = newEvaluationViewModel,
    )
    if (isSharing) shareWindow?.invoke(rubricId) { isSharing = false }
}
