package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_cancel_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_save_draft
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_step_line
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_title
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** × · "New rubric" (serif 22/28) · "Step n of 5 · X"; [trailing] holds the desktop "Save as draft" button. */
@Composable
internal fun WizardHeader(
    step: WizardStep,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 4.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(imageVector = Icons.Default.Close, contentDescription = stringResource(Res.string.rubric_wizard_cancel_cd))
            }
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                Text(
                    text = stringResource(Res.string.rubric_wizard_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif, fontSize = 22.sp, lineHeight = 28.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(
                        Res.string.rubric_wizard_step_line,
                        step.ordinal + 1,
                        WizardStep.entries.size,
                        stringResource(step.labelRes),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            trailing()
        }
    }
}

@Composable
private fun WizardHeaderPreview(darkTheme: Boolean, step: WizardStep, withDraftButton: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        WizardHeader(step = step, onClose = {}) {
            if (withDraftButton) {
                OutlinedButton(onClick = {}) { Text(stringResource(Res.string.rubric_wizard_save_draft)) }
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun WizardHeaderPhoneLightPreview() = WizardHeaderPreview(darkTheme = false, step = WizardStep.Basics, withDraftButton = false)

@Preview(widthDp = 390)
@Composable
private fun WizardHeaderPhoneDarkPreview() = WizardHeaderPreview(darkTheme = true, step = WizardStep.Descriptors, withDraftButton = false)

@Preview(widthDp = 1196)
@Composable
private fun WizardHeaderDesktopLightPreview() = WizardHeaderPreview(darkTheme = false, step = WizardStep.Review, withDraftButton = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun WizardHeaderPhoneHugeFontPreview() = WizardHeaderPreview(darkTheme = false, step = WizardStep.Basics, withDraftButton = false)
