package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_edit_details_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_back_cd
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.EvaluationTopBar
import de.felixlf.gradingscale2.features.rubric.components.PhoneForm
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import org.jetbrains.compose.resources.stringResource

/** A long student name leaves room for the title of the evaluation. */
private val MAX_BUTTON_WIDTH = 320.dp

/** In a low window the title has one line and all of it is in the list, so with large text the button may be wider. */
private val MAX_BUTTON_WIDTH_LOW = 480.dp

/**
 * Evaluation top bar: name, class, rubric and progress; pencil for the details; on desktop also the grading button
 * (board 07). In a compact [form] the second line is in [EvaluationContextItem].
 */
@Composable
internal fun EvaluationHeader(
    uiState: EvaluationUIState,
    layout: CriteriaTreeLayout,
    showsBody: Boolean,
    callbacks: EvaluationCallbacks,
    form: PhoneForm = PhoneForm.Normal,
) {
    EvaluationTopBar(
        title = uiState.name.takeIf { showsBody },
        subtitle = if (showsBody && !form.isCompact) evaluationSubtitle(uiState) else null,
        backContentDescription = stringResource(Res.string.rubric_grading_back_cd),
        onBack = callbacks.onBack,
        layout = layout,
        form = form,
    ) {
        if (showsBody) {
            IconButton(onClick = callbacks.onEditDetails, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = stringResource(Res.string.rubric_evaluation_edit_details_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (layout == CriteriaTreeLayout.Desktop && uiState.showsGradingButton) {
                val maxWidth = if (form.isCompact) fontScaledSize(MAX_BUTTON_WIDTH).coerceAtMost(MAX_BUTTON_WIDTH_LOW) else MAX_BUTTON_WIDTH
                Button(
                    onClick = callbacks.onStartGrading,
                    enabled = uiState.canStartGrading,
                    modifier = Modifier.heightIn(min = 40.dp).widthIn(max = maxWidth),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    GradingButtonText(uiState)
                }
            }
        }
    }
}
