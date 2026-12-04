package de.felixlf.gradingscale2.theme.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_color_hue_indexed
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_section_sub_criterion_tints
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.CriterionHue
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/**
 * Preview section showing parent criterion hues next to 1-sub (30 %) and 4-sub (12 % → 62 %) sRGB tints.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RubricSubCriterionTintsSection(
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(Res.string.rubric_colors_section_sub_criterion_tints),
            style = MaterialTheme.typography.titleMedium,
        )
        Surface(
            color = colorScheme.surfaceContainer,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CriterionHue.entries.forEachIndexed { parentIndex, hue ->
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                Res.string.rubric_color_hue_indexed,
                                hue.position,
                                stringResource(hue.labelRes),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.widthIn(min = 88.dp),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TintSwatch(
                                color = rubricColors.criterionColor(parentIndex),
                                outline = colorScheme.outlineVariant,
                            )
                            TintSwatch(
                                color = rubricColors.subCriterionColor(parentIndex, subIndex = 0, subCount = 1),
                                outline = colorScheme.outlineVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(4) { subIndex ->
                                    TintSwatch(
                                        color = rubricColors.subCriterionColor(
                                            parentSiblingIndex = parentIndex,
                                            subIndex = subIndex,
                                            subCount = 4,
                                        ),
                                        outline = colorScheme.outlineVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun RubricSubCriterionTintsSectionLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.background) {
        RubricSubCriterionTintsSection(modifier = Modifier.padding(16.dp))
    }
}

@Preview
@Composable
private fun RubricSubCriterionTintsSectionDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.background) {
        RubricSubCriterionTintsSection(modifier = Modifier.padding(16.dp))
    }
}
