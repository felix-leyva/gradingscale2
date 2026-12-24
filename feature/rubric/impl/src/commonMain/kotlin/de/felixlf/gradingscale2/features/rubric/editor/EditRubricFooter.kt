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
import de.felixlf.gradingscale2.features.rubric.components.PhoneForm
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.currentContentWidth
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import org.jetbrains.compose.resources.stringResource

/** 12 dp instead of the default 24 dp, so "Use for evaluation" fits one line in a half-width pill at 390 dp. */
private val PILL_PADDING = PaddingValues(horizontal = 12.dp)

/** Below this "evaluation" breaks mid-word; the pills then stack full width instead (spec §11). */
private val PILL_MIN_WIDTH = 140.dp

private val PILL_SPACING = 8.dp
private val SIDE_PADDING = 16.dp

/**
 * Whether the footer may stay in view: always upright. In a low window ([PhoneForm.CompactLow]) only while its pills
 * share one row; stacked they would leave room for hardly more than one field, so they are then the last thing in the
 * scrolling content instead.
 */
@Composable
internal fun isEditorFooterFixed(form: PhoneForm): Boolean =
    form != PhoneForm.CompactLow || currentContentWidth() >= fontScaledSize(PILL_MIN_WIDTH) * 2 + PILL_SPACING + SIDE_PADDING * 2

/** Phone footer: the [actions] ([EditRubricActions]) under a line. In a low window it gives its margins to the content. */
@Composable
internal fun EditRubricFooter(form: PhoneForm, modifier: Modifier = Modifier, actions: @Composable (Modifier) -> Unit) {
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        actions(Modifier.padding(horizontal = SIDE_PADDING, vertical = if (form == PhoneForm.CompactLow) 4.dp else 12.dp))
    }
}

/**
 * Two equal 48 dp pills, "Duplicate" (outlined) and "Use for evaluation" (filled), with the reason above them when the
 * rubric cannot be used ([evaluationBlocker]). An open keyboard hides the reason: on a small phone with large text it
 * would leave no room for the field being typed in. Both pills are disabled while an action runs. Disabled filled uses
 * surfaceContainerHighest like the wizard footer, so it reads as unavailable in both themes. A FlowRow: at large font
 * scales they stack.
 */
@Composable
internal fun EditRubricActions(
    canUseForEvaluation: Boolean,
    evaluationBlocker: EvaluationBlocker?,
    isBusy: Boolean,
    onDuplicate: () -> Unit,
    onUseForEvaluation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (evaluationBlocker != null && !isKeyboardOpen()) {
            EvaluationBlockerText(evaluationBlocker, Modifier.fillMaxWidth().padding(bottom = 12.dp))
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PILL_SPACING),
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

@Composable
private fun EditRubricFooterPreview(
    darkTheme: Boolean,
    evaluationBlocker: EvaluationBlocker? = null,
    isBusy: Boolean = false,
    form: PhoneForm = PhoneForm.Normal,
) = AppTheme(darkTheme = darkTheme) {
    EditRubricFooter(form = form) { modifier ->
        EditRubricActions(
            canUseForEvaluation = evaluationBlocker == null,
            evaluationBlocker = evaluationBlocker,
            isBusy = isBusy,
            onDuplicate = {},
            onUseForEvaluation = {},
            modifier = modifier,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun EditRubricFooterLightPreview() = EditRubricFooterPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun EditRubricFooterUnavailableDarkPreview() =
    EditRubricFooterPreview(darkTheme = true, evaluationBlocker = EvaluationBlocker.NoValidLevels)

@Preview(widthDp = 390)
@Composable
private fun EditRubricFooterNoScaleLightPreview() =
    EditRubricFooterPreview(darkTheme = false, evaluationBlocker = EvaluationBlocker.NoGradeScale)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EditRubricFooterLargeFontPreview() = EditRubricFooterPreview(darkTheme = false, isBusy = true)

@Preview(widthDp = 520)
@Composable
private fun EditRubricFooterLowWindowPreview() = EditRubricFooterPreview(darkTheme = false, form = PhoneForm.CompactLow)
