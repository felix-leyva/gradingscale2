package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_edit_details_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_start_grading
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.EvaluationTopBar
import de.felixlf.gradingscale2.features.rubric.components.evaluationBackDescription
import de.felixlf.gradingscale2.features.rubric.evaluations.evaluationSubtitle
import org.jetbrains.compose.resources.stringResource

/** Evaluation top bar: name, class and progress; pencil for the details; on desktop also "Start grading" (board 07). */
@Composable
internal fun EvaluationHeader(uiState: EvaluationUIState, layout: CriteriaTreeLayout, showsBody: Boolean, callbacks: EvaluationCallbacks) {
    EvaluationTopBar(
        title = uiState.name.takeIf { showsBody },
        subtitle = if (showsBody) evaluationSubtitle(uiState.className, uiState.students.size, uiState.doneCount) else null,
        backContentDescription = evaluationBackDescription(uiState.className),
        onBack = callbacks.onBack,
        layout = layout,
    ) {
        if (showsBody) {
            IconButton(onClick = callbacks.onEditDetails, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = stringResource(Res.string.rubric_evaluation_edit_details_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (layout == CriteriaTreeLayout.Desktop) {
                Button(
                    onClick = callbacks.onStartGrading,
                    enabled = uiState.canStartGrading,
                    modifier = Modifier.heightIn(min = 40.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                ) {
                    Text(stringResource(Res.string.rubric_students_start_grading))
                }
            }
        }
    }
}
