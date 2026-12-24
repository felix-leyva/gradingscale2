package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationCommand
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIState
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.SelectedClass
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.SelectedClassRule
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal

private val NewEvaluationDialogWidth = 560.dp

private val SelectedClassSaver = listSaver<SelectedClass, Any?>(
    save = { listOf(it.classId, it.wasSeen) },
    restore = { (classId, wasSeen) -> SelectedClass(classId as String?, wasSeen as Boolean) },
)

/**
 * Stateful host of the "New evaluation" windows. It keeps the typed name and the choices while New class replaces the
 * form, and shows one window at a time. Nothing is chosen at first: class and rubric of an evaluation cannot be changed
 * later, so the choice is explicit.
 */
@Composable
internal fun NewEvaluationOverlayHost(
    overlay: NewEvaluationOverlay,
    uiState: NewEvaluationUIState,
    layout: AdaptiveLayout,
    onOverlayChange: (NewEvaluationOverlay?) -> Unit,
    onCreate: (NewEvaluationCommand.Create) -> Unit,
    newClassWindow: @Composable (onCreated: (classId: String) -> Unit, onDismiss: () -> Unit) -> Unit,
) {
    val nameState = rememberTextFieldState()
    var selected by rememberSaveable(stateSaver = SelectedClassSaver) { mutableStateOf(SelectedClass()) }
    var selectedRubricId by rememberSaveable { mutableStateOf<String?>(null) }
    var openMenu by remember { mutableStateOf<NewEvaluationMenu?>(null) }
    // Keyed on the chosen id too: a class chosen from options that do not change afterwards must still count as seen.
    LaunchedEffect(uiState.classOptions, uiState.isLoading, selected.classId) {
        if (!uiState.isLoading) selected = SelectedClassRule.next(selected, uiState.classOptions)
    }
    when (overlay) {
        NewEvaluationOverlay.Form -> AdaptiveModal(
            layout = layout,
            onDismissRequest = { onOverlayChange(null) },
            maxWidth = NewEvaluationDialogWidth,
        ) {
            NewEvaluationFormContent(
                nameState = nameState,
                uiState = uiState,
                selectedRubricId = selectedRubricId,
                selectedClassId = selected.classId,
                layout = layout,
                openMenu = openMenu,
                onOpenMenuChange = { openMenu = it },
                onSelectRubric = { selectedRubricId = it },
                onSelectClass = { selected = SelectedClass(it) },
                onNewClass = { onOverlayChange(NewEvaluationOverlay.NewClass) },
                onStartGrading = {
                    selected.classId?.let { onCreate(NewEvaluationCommand.Create(nameState.text.toString(), it, selectedRubricId)) }
                },
                onClose = { onOverlayChange(null) },
            )
        }
        NewEvaluationOverlay.NewClass -> newClassWindow(
            { classId ->
                selected = SelectedClass(classId)
                onOverlayChange(NewEvaluationOverlay.Form)
            },
            { onOverlayChange(NewEvaluationOverlay.Form) },
        )
    }
}
