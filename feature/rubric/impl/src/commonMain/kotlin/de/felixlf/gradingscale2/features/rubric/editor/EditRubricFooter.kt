package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_duplicate
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_use_for_evaluation
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** 12 dp instead of the default 24 dp, so "Use for evaluation" fits one line in a half-width pill at 390 dp. */
private val PILL_PADDING = PaddingValues(horizontal = 12.dp)

/**
 * Phone footer: two equal 48 dp pills, "Duplicate" (outlined) and "Use for evaluation" (filled, disabled until #21
 * passes its callback). Both are disabled while an action runs. Disabled filled uses surfaceContainerHighest like
 * the wizard footer, so it reads as unavailable in both themes.
 */
@Composable
internal fun EditRubricFooter(
    canUseForEvaluation: Boolean,
    isBusy: Boolean,
    onDuplicate: () -> Unit,
    onUseForEvaluation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onDuplicate,
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = PILL_PADDING,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(text = stringResource(Res.string.rubric_editor_duplicate), textAlign = TextAlign.Center)
            }
            Button(
                onClick = onUseForEvaluation,
                enabled = canUseForEvaluation && !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = PILL_PADDING,
                colors = ButtonDefaults.buttonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Text(text = stringResource(Res.string.rubric_editor_use_for_evaluation), textAlign = TextAlign.Center)
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun EditRubricFooterLightPreview() = AppTheme(darkTheme = false) {
    EditRubricFooter(canUseForEvaluation = true, isBusy = false, onDuplicate = {}, onUseForEvaluation = {})
}

@Preview(widthDp = 390)
@Composable
private fun EditRubricFooterUnavailableDarkPreview() = AppTheme(darkTheme = true) {
    EditRubricFooter(canUseForEvaluation = false, isBusy = false, onDuplicate = {}, onUseForEvaluation = {})
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EditRubricFooterLargeFontPreview() = AppTheme(darkTheme = false) {
    EditRubricFooter(canUseForEvaluation = true, isBusy = true, onDuplicate = {}, onUseForEvaluation = {})
}
