package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_preview_share_footnote
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_preview_share_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_title
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsGradePreview
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsPreviewData
import de.felixlf.gradingscale2.features.rubric.components.share.GradeSharePanel
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.state
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

private val ASIDE_SHAPE = RoundedCornerShape(16.dp)

/**
 * Desktop preview aside: steps 1, 2 and 5 show the share of the final grade, step 3 where each grade lands, step 4
 * nothing (the descriptor grid takes the full width). It scrolls on its own so long legends never push the layout.
 */
@Composable
internal fun WizardPreviewAside(
    uiState: CreateRubricUIState,
    modifier: Modifier = Modifier,
) {
    val gradeScale = uiState.gradeScale
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        when (uiState.step) {
            WizardStep.Levels -> if (gradeScale != null) LevelsGradePreview(gradeScale = gradeScale, draft = uiState.levelsDraft)
            WizardStep.Descriptors -> Unit
            WizardStep.Basics, WizardStep.Criteria, WizardStep.Review -> SharePreviewCard(uiState)
        }
    }
}

@Composable
private fun SharePreviewCard(uiState: CreateRubricUIState) {
    val cardColor = MaterialTheme.rubricColors.raisedCard
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ASIDE_SHAPE,
        color = cardColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(Res.string.rubric_wizard_preview_share_title),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = 0.5.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = uiState.leaveDialogTitleName ?: stringResource(Res.string.rubric_wizard_title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (uiState.criteria.isNotEmpty()) {
                GradeSharePanel(
                    criteria = uiState.criteria,
                    gapColor = cardColor,
                    chartSize = 240.dp,
                    caption = { WizardShareCaption() },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
            Text(
                text = stringResource(Res.string.rubric_wizard_preview_share_footnote),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun WizardPreviewAsidePreview(darkTheme: Boolean, uiState: CreateRubricUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        WizardPreviewAside(uiState = uiState, modifier = Modifier.width(440.dp).padding(vertical = 8.dp))
    }
}

@Preview(widthDp = 460, heightDp = 860)
@Composable
private fun WizardPreviewAsideShareLightPreview() = WizardPreviewAsidePreview(darkTheme = false, uiState = state(WizardStep.Basics))

@Preview(widthDp = 460, heightDp = 860)
@Composable
private fun WizardPreviewAsideShareDarkPreview() = WizardPreviewAsidePreview(darkTheme = true, uiState = state(WizardStep.Review))

@Preview(widthDp = 460, heightDp = 860)
@Composable
private fun WizardPreviewAsideSepLevelsLightPreview() = WizardPreviewAsidePreview(
    darkTheme = false,
    uiState = state(WizardStep.Levels, gradeScale = LevelsPreviewData.sep),
)
