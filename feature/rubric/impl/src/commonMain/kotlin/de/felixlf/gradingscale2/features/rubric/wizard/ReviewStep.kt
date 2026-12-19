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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_title
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.MissingDescriptorsSummaryBuilder
import de.felixlf.gradingscale2.entities.features.rubric.wizard.ReviewSummaryBuilder
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.state
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** Step 5: summary card, missing-descriptor banner ("Fill in"), desktop table and the pie where no aside shows it. */
@Composable
internal fun ReviewStep(
    uiState: CreateRubricUIState,
    showsTable: Boolean,
    showsInlineShare: Boolean,
    onCommand: (CreateRubricCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = remember(uiState) {
        ReviewSummaryBuilder.build(
            name = uiState.name,
            subject = uiState.subject,
            scaleName = uiState.gradeScale?.gradeScaleName.orEmpty(),
            criteria = uiState.criteria,
            levels = uiState.levels,
            isGradeMode = uiState.isGradeMode,
        )
    }
    val missing = remember(uiState) {
        MissingDescriptorsSummaryBuilder.build(uiState.emptyDescriptorCells, uiState.criteria, uiState.levels)
    }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(Res.string.rubric_wizard_review_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        ReviewSummaryCard(summary = summary)
        ReviewMissingBanner(
            summary = missing,
            descriptorTotal = uiState.descriptorTotal,
            onFillIn = { onCommand(CreateRubricCommand.FillIn) },
        )
        if (showsTable && uiState.criteria.isNotEmpty()) ReviewCriteriaTable(criteria = uiState.criteria)
        if (showsInlineShare && uiState.criteria.isNotEmpty()) ReviewSharePanel(criteria = uiState.criteria)
    }
}

@Composable
private fun ReviewStepPreview(darkTheme: Boolean, uiState: CreateRubricUIState, isDesktop: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        ReviewStep(
            uiState = uiState,
            showsTable = isDesktop,
            showsInlineShare = !isDesktop,
            onCommand = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(widthDp = 390, heightDp = 1400)
@Composable
private fun ReviewStepPhoneLightPreview() = ReviewStepPreview(darkTheme = false, uiState = state(WizardStep.Review), isDesktop = false)

@Preview(widthDp = 632, heightDp = 900)
@Composable
private fun ReviewStepDesktopDarkPreview() = ReviewStepPreview(darkTheme = true, uiState = state(WizardStep.Review), isDesktop = true)

@Preview(widthDp = 390, heightDp = 700)
@Composable
private fun ReviewStepEmptyLightPreview() = ReviewStepPreview(
    darkTheme = false,
    uiState = state(WizardStep.Review, name = "", subject = "", criteria = persistentListOf()),
    isDesktop = false,
)
