package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_duplicate
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_use_for_an_evaluation
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.EditingTitleButton
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.belowEditingTopBar
import org.jetbrains.compose.resources.stringResource

/**
 * The coloured title with "Duplicate" (outlined) and "Use for an evaluation" (filled), both 40 dp, then "⋮"; all
 * disabled while an action runs. A row below, outside the colour, says why a rubric cannot be used.
 */
@Composable
internal fun EditRubricDesktopHeader(
    uiState: EditRubricUIState,
    canUseForEvaluation: Boolean,
    onBack: () -> Unit,
    onDuplicate: () -> Unit,
    onUseForEvaluation: () -> Unit,
    onDeleteRubric: () -> Unit,
    modifier: Modifier = Modifier,
    onShare: (() -> Unit)? = null,
) {
    val showsActions = !uiState.isLoading && !uiState.isMissing
    val evaluationBlocker = uiState.evaluationBlocker
    Column(modifier = modifier.fillMaxWidth()) {
        EditingRubricTopBar(uiState = uiState, layout = CriteriaTreeLayout.Desktop, onBack = onBack) {
            if (showsActions) {
                ShareRubricButton(onShare = onShare, enabled = !uiState.isBusy)
                EditingTitleButton(
                    text = stringResource(Res.string.rubric_editor_duplicate),
                    onClick = onDuplicate,
                    isFilled = false,
                    enabled = !uiState.isBusy,
                )
                EditingTitleButton(
                    text = stringResource(Res.string.rubric_editor_use_for_an_evaluation),
                    onClick = onUseForEvaluation,
                    isFilled = true,
                    enabled = canUseForEvaluation && !uiState.isBusy,
                )
                EditorMoreMenu(onDeleteRubric = onDeleteRubric, enabled = !uiState.isBusy)
            }
        }
        if (showsActions && evaluationBlocker != null) {
            EvaluationBlockerText(
                blocker = evaluationBlocker,
                modifier = Modifier
                    .align(Alignment.End)
                    .belowEditingTopBar()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp),
            )
        }
    }
}

@Composable
private fun EditRubricDesktopHeaderPreview(darkTheme: Boolean, uiState: EditRubricUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        EditRubricDesktopHeader(
            uiState = uiState,
            canUseForEvaluation = uiState.canUseForEvaluation,
            onBack = {},
            onDuplicate = {},
            onUseForEvaluation = {},
            onDeleteRubric = {},
        )
    }
}

@Preview(widthDp = 1152)
@Composable
private fun EditRubricDesktopHeaderLightPreview() =
    EditRubricDesktopHeaderPreview(darkTheme = false, uiState = EditRubricPreviewData.state())

@Preview(widthDp = 1152)
@Composable
private fun EditRubricDesktopHeaderUnavailableDarkPreview() =
    EditRubricDesktopHeaderPreview(darkTheme = true, uiState = EditRubricPreviewData.withoutLevels())
