package de.felixlf.gradingscale2.features.rubric.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_overview_back_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_overview_not_found
import de.felixlf.gradingscale2.entities.features.rubric.overview.RubricOverviewUIState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.ReviewSummaryBuilder
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsPreviewData
import de.felixlf.gradingscale2.features.rubric.wizard.ReviewSharePanel
import de.felixlf.gradingscale2.features.rubric.wizard.ReviewSummaryCard
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** Read-only summary of a saved rubric: back arrow + name, the wizard's summary card and the share pie. */
@Composable
internal fun RubricOverviewContent(
    uiState: RubricOverviewUIState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rubric = uiState.rubric
    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.rubric_overview_back_cd))
            }
            if (rubric != null) {
                Text(
                    text = rubric.name.ifBlank { stringResource(Res.string.rubric_criteria_name_missing) },
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
        when {
            uiState.isLoading -> Unit
            rubric == null -> Text(
                text = stringResource(Res.string.rubric_overview_not_found),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(16.dp),
            )
            else -> {
                val levels = remember(rubric, uiState.gradeScale) {
                    uiState.gradeScale?.let { Levels.forLevelMode(rubric.levelMode, it) } ?: persistentListOf()
                }
                val summary = remember(rubric, uiState.gradeScale) {
                    ReviewSummaryBuilder.build(
                        name = rubric.name,
                        subject = rubric.subject,
                        scaleName = uiState.gradeScale?.gradeScaleName.orEmpty(),
                        criteria = rubric.criteria,
                        levels = levels,
                        isGradeMode = levels.isNotEmpty() && levels.all { it.grade != null },
                    )
                }
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ReviewSummaryCard(summary = summary)
                    if (rubric.criteria.isNotEmpty()) ReviewSharePanel(criteria = rubric.criteria)
                }
            }
        }
    }
}

@Composable
private fun RubricOverviewContentPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface {
        RubricOverviewContent(
            uiState = RubricOverviewUIState(
                isLoading = false,
                rubric = Rubric(
                    id = "r1",
                    name = "Oral exam, year 9",
                    subject = "Spanish",
                    gradeScaleId = LevelsPreviewData.grundschule.id,
                    criteria = WizardPreviewData.oralExamCriteria,
                ),
                gradeScale = LevelsPreviewData.grundschule,
            ),
            onBack = {},
        )
    }
}

@Preview(widthDp = 390, heightDp = 900)
@Composable
private fun RubricOverviewContentLightPreview() = RubricOverviewContentPreview(darkTheme = false)

@Preview(widthDp = 390, heightDp = 900)
@Composable
private fun RubricOverviewContentDarkPreview() = RubricOverviewContentPreview(darkTheme = true)
