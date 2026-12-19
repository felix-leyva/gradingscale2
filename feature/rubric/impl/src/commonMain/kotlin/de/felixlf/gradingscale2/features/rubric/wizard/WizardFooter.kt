package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_back
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_next
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_next_to
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_save
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStepNavigator
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Back (hidden on step 1) and Next / "Save rubric". Phone: both buttons share the width; desktop: aligned end with
 * "Next: Criteria" style labels. Disabled Next uses surfaceContainerHighest so it reads as unavailable in both themes.
 */
@Composable
internal fun WizardFooter(
    step: WizardStep,
    canProceed: Boolean,
    isDesktop: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showsBack = step != WizardStep.Basics
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, if (isDesktop) Alignment.End else Alignment.Start),
        ) {
            val buttonModifier = if (isDesktop) Modifier.heightIn(min = 48.dp) else Modifier.weight(1f).heightIn(min = 48.dp)
            if (showsBack) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = buttonModifier,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text(text = stringResource(Res.string.rubric_wizard_back), textAlign = TextAlign.Center)
                }
            }
            Button(
                onClick = onNext,
                enabled = canProceed,
                modifier = buttonModifier,
                colors = ButtonDefaults.buttonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Text(text = nextLabel(step, isDesktop), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun nextLabel(step: WizardStep, isDesktop: Boolean): String {
    val next = WizardStepNavigator.next(step) ?: return stringResource(Res.string.rubric_wizard_save)
    return if (isDesktop) {
        stringResource(Res.string.rubric_wizard_next_to, stringResource(next.labelRes))
    } else {
        stringResource(Res.string.rubric_wizard_next)
    }
}

@Composable
private fun WizardFooterPreview(darkTheme: Boolean, step: WizardStep, canProceed: Boolean, isDesktop: Boolean) =
    AppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            WizardFooter(step = step, canProceed = canProceed, isDesktop = isDesktop, onBack = {}, onNext = {})
        }
    }

@Preview(widthDp = 390)
@Composable
private fun WizardFooterPhoneFirstLightPreview() =
    WizardFooterPreview(darkTheme = false, step = WizardStep.Basics, canProceed = true, isDesktop = false)

@Preview(widthDp = 390)
@Composable
private fun WizardFooterPhoneDisabledDarkPreview() =
    WizardFooterPreview(darkTheme = true, step = WizardStep.Levels, canProceed = false, isDesktop = false)

@Preview(widthDp = 390)
@Composable
private fun WizardFooterPhoneSaveLightPreview() =
    WizardFooterPreview(darkTheme = false, step = WizardStep.Review, canProceed = true, isDesktop = false)

@Preview(widthDp = 1196)
@Composable
private fun WizardFooterDesktopLightPreview() =
    WizardFooterPreview(darkTheme = false, step = WizardStep.Levels, canProceed = true, isDesktop = true)
