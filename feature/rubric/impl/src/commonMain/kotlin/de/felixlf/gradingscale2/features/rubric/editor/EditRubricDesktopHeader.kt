package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_duplicate
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_use_for_an_evaluation
import de.felixlf.gradingscale2.entities.features.rubric.editor.EvaluationBlocker
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * ← · "Edit rubric" (serif 24/32) · "Duplicate" (outlined) · "Use for an evaluation" (filled), both 40 dp and disabled
 * while an action runs; no save label on desktop (OQ-2). Screen 7. A row below says why a rubric cannot be used.
 */
@Composable
internal fun EditRubricDesktopHeader(
    canUseForEvaluation: Boolean,
    evaluationBlocker: EvaluationBlocker?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onDuplicate: () -> Unit,
    onUseForEvaluation: () -> Unit,
    modifier: Modifier = Modifier,
    showsActions: Boolean = true,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditorBackButton(onBack = onBack)
            EditorTitle(fontSize = 24.sp, lineHeight = 32.sp, modifier = Modifier.weight(1f))
            if (showsActions) {
                OutlinedButton(
                    onClick = onDuplicate,
                    enabled = !isBusy,
                    modifier = Modifier.heightIn(min = 40.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text(stringResource(Res.string.rubric_editor_duplicate))
                }
                Button(
                    onClick = onUseForEvaluation,
                    enabled = canUseForEvaluation && !isBusy,
                    modifier = Modifier.heightIn(min = 40.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                ) {
                    Text(stringResource(Res.string.rubric_editor_use_for_an_evaluation))
                }
            }
        }
        if (showsActions && evaluationBlocker != null) {
            EvaluationBlockerText(
                blocker = evaluationBlocker,
                modifier = Modifier.align(Alignment.End).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun EditRubricDesktopHeaderPreview(darkTheme: Boolean, evaluationBlocker: EvaluationBlocker?) =
    AppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            EditRubricDesktopHeader(
                canUseForEvaluation = evaluationBlocker == null,
                evaluationBlocker = evaluationBlocker,
                isBusy = false,
                onBack = {},
                onDuplicate = {},
                onUseForEvaluation = {},
            )
        }
    }

@Preview(widthDp = 1152)
@Composable
private fun EditRubricDesktopHeaderLightPreview() =
    EditRubricDesktopHeaderPreview(darkTheme = false, evaluationBlocker = null)

@Preview(widthDp = 1152)
@Composable
private fun EditRubricDesktopHeaderUnavailableDarkPreview() =
    EditRubricDesktopHeaderPreview(darkTheme = true, evaluationBlocker = EvaluationBlocker.NoValidLevels)
