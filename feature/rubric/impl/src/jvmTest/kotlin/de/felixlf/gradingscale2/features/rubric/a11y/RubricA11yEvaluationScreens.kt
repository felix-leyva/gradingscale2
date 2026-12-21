package de.felixlf.gradingscale2.features.rubric.a11y

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListItem
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListUIState
import de.felixlf.gradingscale2.features.rubric.components.ConfirmContent
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationDetailsContent
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationDetailsMode
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationListContent
import de.felixlf.gradingscale2.features.rubric.list.RubricListContent
import de.felixlf.gradingscale2.features.rubric.students.EvaluationCallbacks
import de.felixlf.gradingscale2.features.rubric.students.EvaluationContent
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.features.rubric.students.PasteStudentsContent
import de.felixlf.gradingscale2.features.rubric.students.StudentNameContent
import kotlinx.collections.immutable.persistentListOf

private val rubricList = RubricListUIState(
    isLoading = false,
    drafts = persistentListOf(RubricListItem(id = "d1", name = "", subject = null)),
    rubrics = persistentListOf(
        RubricListItem(id = "r1", name = "Oral exam, year 9", subject = "Spanish"),
        RubricListItem(id = "r2", name = "Essay on the causes of the First World War", subject = "History"),
    ),
)

/** Rubric list, evaluation list + details form, students screen + name / paste forms + remove confirmation. */
internal fun rubricA11yEvaluationScreens(): List<RubricA11yScreen> = listOf(
    RubricA11yScreen.phone("rubric-list") { RubricListContent(uiState = rubricList, onCreateRubric = {}, onOpenRubric = {}) },
    RubricA11yScreen.phone("evaluation-list-phone") { EvaluationList(CriteriaTreeLayout.Phone) },
    RubricA11yScreen.desktop("evaluation-list-desktop") { EvaluationList(CriteriaTreeLayout.Desktop) },
    RubricA11yScreen.phone("evaluation-details-sheet", RubricA11yFrame.PhoneSheet) { EvaluationDetails(CriteriaTreeLayout.Phone) },
    RubricA11yScreen.desktop("evaluation-details-dialog", RubricA11yFrame.DesktopDialog(maxWidthDp = 440)) {
        EvaluationDetails(CriteriaTreeLayout.Desktop)
    },
    RubricA11yScreen.phone("students-phone") { Students(CriteriaTreeLayout.Phone) },
    RubricA11yScreen.desktop("students-desktop") { Students(CriteriaTreeLayout.Desktop) },
    RubricA11yScreen.phone("students-name-sheet", RubricA11yFrame.PhoneSheet) {
        StudentNameContent(
            initialName = "Maximilian Alexander von Hohenstein",
            layout = CriteriaTreeLayout.Phone,
            onSave = {},
            onCancel = {},
        )
    },
    RubricA11yScreen.phone("students-paste-sheet", RubricA11yFrame.PhoneSheet) {
        PasteStudentsContent(
            layout = CriteriaTreeLayout.Phone,
            onAdd = {},
            onCancel = {},
            initialText = "Anna Becker\nLena Fischer\nPaul Weber",
        )
    },
    RubricA11yScreen.phone("students-remove-sheet", RubricA11yFrame.PhoneSheet) {
        ConfirmContent(
            title = "Remove Maximilian Alexander von Hohenstein-Liebenfels?",
            body = "Their grades in this evaluation are deleted.",
            confirmLabel = "Remove",
            layout = CriteriaTreeLayout.Phone,
            onConfirm = {},
            onCancel = {},
        )
    },
)

@Composable
private fun EvaluationList(layout: CriteriaTreeLayout) {
    EvaluationListContent(
        uiState = EvaluationPreviewData.list(),
        layout = layout,
        snackbarHostState = remember { SnackbarHostState() },
        onBack = {},
        onNewEvaluation = {},
        onOpen = {},
        onEdit = {},
    )
}

@Composable
private fun EvaluationDetails(layout: CriteriaTreeLayout) {
    EvaluationDetailsContent(
        mode = EvaluationDetailsMode.Create,
        initialName = "Spanish oral exam",
        initialGroupName = "9b",
        layout = layout,
        onSubmit = { _, _ -> },
        onCancel = {},
    )
}

@Composable
private fun Students(layout: CriteriaTreeLayout) {
    EvaluationContent(
        uiState = EvaluationPreviewData.evaluation(),
        layout = layout,
        openMenuStudentId = null,
        callbacks = EvaluationCallbacks(),
        snackbarHostState = remember { SnackbarHostState() },
    )
}
