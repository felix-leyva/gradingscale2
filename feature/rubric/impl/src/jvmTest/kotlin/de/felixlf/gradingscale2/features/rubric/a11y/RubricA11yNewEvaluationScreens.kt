package de.felixlf.gradingscale2.features.rubric.a11y

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationClassOption
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIState
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationClassMenuItems
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationFormContent
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationPreviewData
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

private const val DIALOG_WIDTH = 560

/** The class field: the dialog without its 24 dp insets. */
private const val MENU_WIDTH = 512

/** "New evaluation" (#48, boards 60 / 66) with its class states: chosen, none chosen, no classes, marked, 14 classes, creating. */
internal fun rubricA11yNewEvaluationScreens(): List<RubricA11yScreen> = with(NewEvaluationPreviewData) {
    listOf(
        phone("chosen", boardClasses, selectedClassId = "9b"),
        phone("nothing-chosen", boardClasses, selectedClassId = null, name = ""),
        phone("no-classes", persistentListOf(), selectedClassId = null, name = ""),
        phone("marked", markedClasses, selectedClassId = LONG_NAME),
        phone("name-missing-chosen", markedClasses, selectedClassId = UNNAMED_ID),
        phone("many-classes", manyClasses, selectedClassId = "9b"),
        phone("creating", boardClasses, selectedClassId = "9b", isCreating = true),
        desktop("chosen", boardClasses, selectedClassId = "9b"),
        desktop("nothing-chosen", boardClasses, selectedClassId = null, name = ""),
        desktop("empty-class", markedClasses, selectedClassId = "10b"),
        desktop("name-missing", markedClasses, selectedClassId = UNNAMED_ID),
        desktop("long-name", markedClasses, selectedClassId = LONG_NAME),
        desktop("full-roster", manyClasses, selectedClassId = "Orchestra"),
        RubricA11yScreen.phone("new-evaluation-sheet-free-rubric", RubricA11yFrame.PhoneSheet) { FreeRubricForm(AdaptiveLayout.Phone) },
        RubricA11yScreen.desktopDialog(
            "new-evaluation-dialog-free-rubric",
            maxWidthDp = DIALOG_WIDTH,
        ) { FreeRubricForm(AdaptiveLayout.Desktop) },
        menu("", isNewClassEnabled = true),
        menu("-creating", isNewClassEnabled = false),
    )
}

private fun phone(
    state: String,
    options: ImmutableList<EvaluationClassOption>,
    selectedClassId: String?,
    name: String = "Spanish oral exam",
    isCreating: Boolean = false,
) =
    RubricA11yScreen.phone("new-evaluation-sheet-$state", RubricA11yFrame.PhoneSheet) {
        NewEvaluationForm(
            layout = AdaptiveLayout.Phone,
            uiState = NewEvaluationPreviewData.fixedRubric(options).copy(isCreating = isCreating),
            selectedRubricId = null,
            selectedClassId = selectedClassId,
            name = name,
        )
    }

private fun desktop(
    state: String,
    options: ImmutableList<EvaluationClassOption>,
    selectedClassId: String?,
    name: String = "Spanish oral exam",
) =
    RubricA11yScreen.desktopDialog("new-evaluation-dialog-$state", maxWidthDp = DIALOG_WIDTH) {
        NewEvaluationForm(
            layout = AdaptiveLayout.Desktop,
            uiState = NewEvaluationPreviewData.fixedRubric(options),
            selectedRubricId = null,
            selectedClassId = selectedClassId,
            name = name,
        )
    }

private fun menu(state: String, isNewClassEnabled: Boolean) =
    RubricA11yScreen("new-evaluation-menu$state", RubricA11yFrame.Screen, RubricA11yVariant.desktopDialog) {
        ClassMenu(NewEvaluationPreviewData.markedClasses, isNewClassEnabled)
    }

@Composable
private fun NewEvaluationForm(
    layout: AdaptiveLayout,
    uiState: NewEvaluationUIState,
    selectedRubricId: String?,
    selectedClassId: String?,
    name: String,
) = NewEvaluationFormContent(
    nameState = rememberTextFieldState(name),
    uiState = uiState,
    selectedRubricId = selectedRubricId,
    selectedClassId = selectedClassId,
    layout = layout,
    openMenu = null,
    onOpenMenuChange = {},
    onSelectRubric = {},
    onSelectClass = {},
    onNewClass = {},
    onStartGrading = {},
    onClose = {},
)

@Composable
private fun FreeRubricForm(layout: AdaptiveLayout) = NewEvaluationForm(
    layout = layout,
    uiState = NewEvaluationPreviewData.freeRubric(),
    selectedRubricId = NewEvaluationPreviewData.rubrics.last().rubricId,
    selectedClassId = "9b",
    name = "Spanish oral exam",
)

/** The menu's rows on a menu surface as wide as the field: the popup itself does not render headlessly. */
@Composable
private fun ClassMenu(options: ImmutableList<EvaluationClassOption>, isNewClassEnabled: Boolean) {
    // The box takes the frame's minimum size, which would otherwise stretch the menu over the whole window.
    Box(modifier = Modifier.padding(24.dp)) {
        Surface(modifier = Modifier.width(MENU_WIDTH.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column { EvaluationClassMenuItems(options = options, isNewClassEnabled = isNewClassEnabled, onSelect = {}, onNewClass = {}) }
        }
    }
}
