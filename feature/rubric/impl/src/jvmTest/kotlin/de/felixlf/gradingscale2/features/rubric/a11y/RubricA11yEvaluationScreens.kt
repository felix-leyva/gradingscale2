package de.felixlf.gradingscale2.features.rubric.a11y

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete_title
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIState
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListItem
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListUIState
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationDetailsContent
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationListCallbacks
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationListContent
import de.felixlf.gradingscale2.features.rubric.list.RubricListContent
import de.felixlf.gradingscale2.features.rubric.students.EvaluationCallbacks
import de.felixlf.gradingscale2.features.rubric.students.EvaluationContent
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.uicomponents.adaptive.ConfirmContent
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

private val rubricList = RubricListUIState(
    isLoading = false,
    drafts = persistentListOf(RubricListItem(id = "d1", name = "", subject = null)),
    rubrics = persistentListOf(
        RubricListItem(id = "r1", name = "Oral exam, year 9", subject = "Spanish"),
        RubricListItem(id = "r2", name = "Essay on the causes of the First World War", subject = "History"),
    ),
)

/** Rubric list, evaluation list, the evaluation's read-only students, its details form and delete confirmation. */
internal fun rubricA11yEvaluationScreens(): List<RubricA11yScreen> = listOf(
    RubricA11yScreen.phone("rubric-list") { RubricList(CriteriaTreeLayout.Phone) },
    RubricA11yScreen.desktop("rubric-list-desktop") { RubricList(CriteriaTreeLayout.Desktop) },
    RubricA11yScreen.phone("evaluation-list-phone") { EvaluationList(CriteriaTreeLayout.Phone) },
    RubricA11yScreen.phone("evaluation-list-phone-archived") {
        EvaluationList(CriteriaTreeLayout.Phone, EvaluationPreviewData.listArchived)
    },
    RubricA11yScreen.phone("evaluation-list-phone-empty") { EvaluationList(CriteriaTreeLayout.Phone, EvaluationPreviewData.listEmpty) },
    RubricA11yScreen.phone("evaluation-list-phone-no-rubric") {
        EvaluationList(CriteriaTreeLayout.Phone, EvaluationPreviewData.listWithoutRubric)
    },
    RubricA11yScreen.desktop("evaluation-list-desktop") { EvaluationList(CriteriaTreeLayout.Desktop) },
    RubricA11yScreen.phone("evaluation-details-sheet", RubricA11yFrame.PhoneSheet) { EvaluationDetails(CriteriaTreeLayout.Phone) },
    RubricA11yScreen.phone("evaluation-delete-sheet", RubricA11yFrame.PhoneSheet) { DeleteEvaluation(CriteriaTreeLayout.Phone) },
    RubricA11yScreen.desktopDialog("evaluation-details-dialog", maxWidthDp = 440) { EvaluationDetails(CriteriaTreeLayout.Desktop) },
    RubricA11yScreen.desktopDialog("evaluation-delete-dialog", maxWidthDp = 440) { DeleteEvaluation(CriteriaTreeLayout.Desktop) },
) + studentScreens(CriteriaTreeLayout.Phone) + studentScreens(CriteriaTreeLayout.Desktop)

/** The read-only roster: as on the boards, a whole class, no students, a long and a missing class name; the same with leavers. */
private fun studentScreens(layout: CriteriaTreeLayout): List<RubricA11yScreen> = with(EvaluationPreviewData) {
    listOf(
        students("", layout, evaluation()),
        students("-full-class", layout, evaluation(students = fullClass)),
        students("-empty", layout, evaluation(students = persistentListOf())),
        students("-long-class-name", layout, evaluation(className = LONG_CLASS_NAME)),
        students("-class-unnamed", layout, evaluation(className = "")),
        students("-all-done", layout, allDone),
        students("-unavailable", layout, unavailable),
        students("-leavers", layout, withLeavers()),
        students("-leavers-long-class-name", layout, withLeavers(className = LONG_CLASS_NAME)),
        students("-leavers-class-unnamed", layout, withLeavers(className = "")),
    )
}

private fun students(state: String, layout: CriteriaTreeLayout, uiState: EvaluationUIState): RubricA11yScreen = when (layout) {
    CriteriaTreeLayout.Phone -> RubricA11yScreen.phone("students-phone$state") { Students(uiState, layout) }
    CriteriaTreeLayout.Desktop -> RubricA11yScreen("students-desktop$state", RubricA11yFrame.Screen, RubricA11yVariant.desktopDialog) {
        Students(uiState, layout)
    }
}

@Composable
private fun RubricList(layout: CriteriaTreeLayout) =
    RubricListContent(uiState = rubricList, layout = layout, onCreateRubric = {}, onOpenRubric = {})

@Composable
private fun EvaluationList(layout: CriteriaTreeLayout, uiState: EvaluationListUIState = EvaluationPreviewData.list()) {
    EvaluationListContent(
        uiState = uiState,
        isRubricOpen = false,
        layout = layout,
        snackbarHostState = remember { SnackbarHostState() },
        callbacks = EvaluationListCallbacks(),
    )
}

@Composable
private fun EvaluationDetails(layout: CriteriaTreeLayout) = EvaluationDetailsContent(
    nameState = rememberTextFieldState("Spanish oral exam"),
    layout = layout,
    onSubmit = {},
    onCancel = {},
    onDelete = {},
)

@Composable
private fun DeleteEvaluation(layout: CriteriaTreeLayout) = ConfirmContent(
    title = stringResource(Res.string.rubric_evaluation_delete_title, "Spanish oral exam"),
    body = stringResource(Res.string.rubric_evaluation_delete_body),
    confirmLabel = stringResource(Res.string.rubric_evaluation_delete),
    layout = layout,
    onConfirm = {},
    onCancel = {},
)

@Composable
private fun Students(uiState: EvaluationUIState, layout: CriteriaTreeLayout) {
    EvaluationContent(
        uiState = uiState,
        layout = layout,
        callbacks = EvaluationCallbacks(),
        snackbarHostState = remember { SnackbarHostState() },
    )
}
