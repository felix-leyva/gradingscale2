package de.felixlf.gradingscale2.theme.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_color_hue_indexed
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_section_criterion_palette
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.CriterionHue
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/**
 * Preview section displaying all 8 categorical sibling colours from [CriterionHue].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RubricCriterionPaletteSection(
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(Res.string.rubric_colors_section_criterion_palette),
            style = MaterialTheme.typography.titleMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CriterionHue.entries.forEachIndexed { index, hue ->
                Surface(
                    color = rubricColors.raisedCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(rubricColors.criterionColor(index)),
                        )
                        Text(
                            text = stringResource(
                                Res.string.rubric_color_hue_indexed,
                                hue.position,
                                stringResource(hue.labelRes),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun RubricCriterionPaletteSectionLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.background) {
        RubricCriterionPaletteSection(modifier = Modifier.padding(16.dp))
    }
}

@Preview
@Composable
private fun RubricCriterionPaletteSectionDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.background) {
        RubricCriterionPaletteSection(modifier = Modifier.padding(16.dp))
    }
}
