package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_criteria_help
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_criteria_title
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricCommand
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTree
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeCallbacks
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.oralExamCriteria
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * Step 2 hosts #14's CriteriaTree. A new rubric has no grades yet, so deletes need no confirmation; the pie button only
 * appears where no preview aside shows the share already. The Undo of a delete goes to the wizard's [snackbarHostState]:
 * a second host at the same edge would lie under its message.
 */
@Composable
internal fun CriteriaStep(
    criteria: PersistentList<Criterion>,
    layout: CriteriaTreeLayout,
    showsPieButton: Boolean,
    onCommand: (CreateRubricCommand) -> Unit,
    onWeightClick: (WeightEditRequest) -> Unit,
    onPieClick: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val callbacks = remember(onCommand, onWeightClick, onPieClick, showsPieButton) {
        CriteriaTreeCallbacks(
            onCriteriaChange = { onCommand(CreateRubricCommand.UpdateCriteria(it)) },
            onWeightClick = onWeightClick,
            onPieClick = onPieClick.takeIf { showsPieButton },
        )
    }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.rubric_wizard_criteria_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(Res.string.rubric_wizard_criteria_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CriteriaTree(criteria = criteria, callbacks = callbacks, layout = layout, snackbarHostState = snackbarHostState)
    }
}

@Composable
private fun CriteriaStepPreview(darkTheme: Boolean, criteria: PersistentList<Criterion>, layout: CriteriaTreeLayout) =
    AppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            CriteriaStep(
                criteria = criteria,
                layout = layout,
                showsPieButton = layout == CriteriaTreeLayout.Phone,
                onCommand = {},
                onWeightClick = {},
                onPieClick = {},
                snackbarHostState = remember { SnackbarHostState() },
                modifier = Modifier.padding(16.dp),
            )
        }
    }

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun CriteriaStepPhoneLightPreview() = CriteriaStepPreview(
    darkTheme = false,
    criteria = oralExamCriteria,
    layout = CriteriaTreeLayout.Phone,
)

@Preview(widthDp = 680, heightDp = 844)
@Composable
private fun CriteriaStepDesktopDarkPreview() = CriteriaStepPreview(
    darkTheme = true,
    criteria = oralExamCriteria,
    layout = CriteriaTreeLayout.Desktop,
)

@Preview(widthDp = 390, heightDp = 600)
@Composable
private fun CriteriaStepEmptyLightPreview() = CriteriaStepPreview(
    darkTheme = false,
    criteria = persistentListOf(),
    layout = CriteriaTreeLayout.Phone,
)
