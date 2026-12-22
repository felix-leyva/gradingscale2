package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_duplicate
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_use_for_evaluation
import de.felixlf.gradingscale2.entities.features.rubric.editor.EvaluationBlocker
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import org.jetbrains.compose.resources.stringResource

/** 12 dp instead of the default 24 dp, so "Use for evaluation" fits one line in a half-width pill at 390 dp. */
private val PILL_PADDING = PaddingValues(horizontal = 12.dp)

/** Below this "evaluation" breaks mid-word; the pills then stack full width instead (spec §11). */
private val PILL_MIN_WIDTH = 140.dp

/**
 * Phone footer: two equal 48 dp pills, "Duplicate" (outlined) and "Use for evaluation" (filled), with the reason above
 * them when the rubric cannot be used ([evaluationBlocker]). An open keyboard hides the reason: on a small phone with
 * large text it would leave no room for the field being typed in. Both pills are disabled while an action runs. Disabled
 * filled uses surfaceContainerHighest like the wizard footer, so it reads as unavailable in both themes. A FlowRow: at
 * large font scales they stack.
 */
@Composable
internal fun EditRubricFooter(
    canUseForEvaluation: Boolean,
    evaluationBlocker: EvaluationBlocker?,
    isBusy: Boolean,
    onDuplicate: () -> Unit,
    onUseForEvaluation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        if (evaluationBlocker != null && !isKeyboardOpen()) {
            EvaluationBlockerText(evaluationBlocker, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp))
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val pillModifier = Modifier.weight(1f).widthIn(min = fontScaledSize(PILL_MIN_WIDTH)).heightIn(min = 48.dp)
            OutlinedButton(
                onClick = onDuplicate,
                enabled = !isBusy,
                modifier = pillModifier,
                contentPadding = PILL_PADDING,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(text = stringResource(Res.string.rubric_editor_duplicate), textAlign = TextAlign.Center)
            }
            Button(
                onClick = onUseForEvaluation,
                enabled = canUseForEvaluation && !isBusy,
                modifier = pillModifier,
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

/** Derived, because the raw inset changes on every frame of the keyboard animation. */
@Composable
private fun isKeyboardOpen(): Boolean {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val isOpen by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    return isOpen
}

@Preview(widthDp = 390)
@Composable
private fun EditRubricFooterLightPreview() = AppTheme(darkTheme = false) {
    EditRubricFooter(canUseForEvaluation = true, evaluationBlocker = null, isBusy = false, onDuplicate = {}, onUseForEvaluation = {})
}

@Preview(widthDp = 390)
@Composable
private fun EditRubricFooterUnavailableDarkPreview() = AppTheme(darkTheme = true) {
    EditRubricFooter(
        canUseForEvaluation = false,
        evaluationBlocker = EvaluationBlocker.NoValidLevels,
        isBusy = false,
        onDuplicate = {},
        onUseForEvaluation = {},
    )
}

@Preview(widthDp = 390)
@Composable
private fun EditRubricFooterNoScaleLightPreview() = AppTheme(darkTheme = false) {
    EditRubricFooter(
        canUseForEvaluation = false,
        evaluationBlocker = EvaluationBlocker.NoGradeScale,
        isBusy = false,
        onDuplicate = {},
        onUseForEvaluation = {},
    )
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EditRubricFooterLargeFontPreview() = AppTheme(darkTheme = false) {
    EditRubricFooter(canUseForEvaluation = true, evaluationBlocker = null, isBusy = true, onDuplicate = {}, onUseForEvaluation = {})
}
