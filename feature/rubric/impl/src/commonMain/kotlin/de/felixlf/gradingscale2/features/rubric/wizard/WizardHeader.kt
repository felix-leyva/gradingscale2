package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_cancel_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_save_draft
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_step_line
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_title
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.EditingTitleButton
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.EditingTopBar
import de.felixlf.gradingscale2.uicomponents.adaptive.TitleIconButton
import org.jetbrains.compose.resources.stringResource

/** × · "New rubric" · "Step n of 5 · X" in the editing colour; [trailing] holds the desktop "Save as draft" button. */
@Composable
internal fun WizardHeader(
    step: WizardStep,
    layout: CriteriaTreeLayout,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    EditingTopBar(
        title = stringResource(Res.string.rubric_wizard_title),
        context = stringResource(
            Res.string.rubric_wizard_step_line,
            step.ordinal + 1,
            WizardStep.entries.size,
            stringResource(step.labelRes),
        ),
        layout = layout,
        modifier = modifier,
        navigationIcon = { TitleIconButton(Icons.Default.Close, stringResource(Res.string.rubric_wizard_cancel_cd), onClose) },
        actions = trailing,
    )
}

@Composable
private fun WizardHeaderPreview(darkTheme: Boolean, step: WizardStep, withDraftButton: Boolean) = AppTheme(darkTheme = darkTheme) {
    WizardHeader(step = step, layout = if (withDraftButton) CriteriaTreeLayout.Desktop else CriteriaTreeLayout.Phone, onClose = {}) {
        if (withDraftButton) EditingTitleButton(stringResource(Res.string.rubric_wizard_save_draft), onClick = {}, isFilled = false)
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
