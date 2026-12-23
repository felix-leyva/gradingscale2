package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_basics_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_name_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_no_scale
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_deleted
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_subject_label
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.GradeScaleSummaryBuilder
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsPreviewData
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.state
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextField
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** Step 1: name (marked, never blocking, when blank), optional subject, grading scale + its help line. */
@Composable
internal fun BasicsStep(
    uiState: CreateRubricUIState,
    isDesktop: Boolean,
    isScalePickerOpen: Boolean,
    onCommand: (CreateRubricCommand) -> Unit,
    onScalePickerChange: (open: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(Res.string.rubric_wizard_basics_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (uiState.isGradeScaleDeleted) ScaleDeletedMessage()
        LabeledTextField(
            value = uiState.name,
            onValueChange = { onCommand(CreateRubricCommand.SetName(it)) },
            label = stringResource(Res.string.rubric_wizard_name_label),
            missingPlaceholder = stringResource(Res.string.rubric_criteria_name_missing),
        )
        LabeledTextField(
            value = uiState.subject,
            onValueChange = { onCommand(CreateRubricCommand.SetSubject(it)) },
            label = stringResource(Res.string.rubric_wizard_subject_label),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GradeScaleField(
                gradeScales = uiState.gradeScales,
                selected = uiState.gradeScale,
                isExpanded = isScalePickerOpen,
                showsMenu = isDesktop,
                onExpandedChange = onScalePickerChange,
                onSelect = { onCommand(CreateRubricCommand.SelectGradeScale(it)) },
            )
            ScaleHelpLine(uiState)
        }
    }
}

@Composable
private fun ScaleHelpLine(uiState: CreateRubricUIState) {
    val gradeScale = uiState.gradeScale
    if (gradeScale != null) {
        Text(
            text = gradeScaleHelpText(GradeScaleSummaryBuilder.build(gradeScale)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else if (!uiState.isLoading && uiState.gradeScales.isEmpty()) {
        Text(
            text = stringResource(Res.string.rubric_wizard_no_scale),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

/** Above the fields, not at the scale: it explains why the wizard is back at step 1, also on screens that must scroll. */
@Composable
private fun ScaleDeletedMessage() = Text(
    text = stringResource(Res.string.rubric_wizard_scale_deleted),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.error,
)

@Composable
private fun BasicsStepPreview(
    darkTheme: Boolean,
    uiState: CreateRubricUIState,
    isDesktop: Boolean = false,
) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        BasicsStep(
            uiState = uiState,
            isDesktop = isDesktop,
            isScalePickerOpen = false,
            onCommand = {},
            onScalePickerChange = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(widthDp = 390, heightDp = 600)
@Composable
private fun BasicsStepLightPreview() = BasicsStepPreview(darkTheme = false, uiState = state(WizardStep.Basics))

@Preview(widthDp = 390, heightDp = 600)
@Composable
private fun BasicsStepNameMissingDarkPreview() = BasicsStepPreview(darkTheme = true, uiState = state(WizardStep.Basics, name = ""))

@Preview(widthDp = 390, heightDp = 600)
@Composable
private fun BasicsStepAllScalesDeletedLightPreview() = BasicsStepPreview(
    darkTheme = false,
    uiState = state(WizardStep.Basics, scales = persistentListOf()),
)

@Preview(widthDp = 390, heightDp = 600)
@Composable
private fun BasicsStepScaleDeletedDarkPreview() = BasicsStepPreview(darkTheme = true, uiState = WizardPreviewData.scaleDeleted())

@Preview(widthDp = 680, heightDp = 600)
@Composable
private fun BasicsStepDesktopScaleDeletedLightPreview() = BasicsStepPreview(
    darkTheme = false,
    uiState = WizardPreviewData.scaleDeleted(),
    isDesktop = true,
)

@Preview(widthDp = 680, heightDp = 600)
@Composable
private fun BasicsStepDesktopKmkLightPreview() = BasicsStepPreview(
    darkTheme = false,
    uiState = state(WizardStep.Basics, gradeScale = LevelsPreviewData.kmk),
    isDesktop = true,
)
