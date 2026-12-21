package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_mode_custom
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_mode_group_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_mode_one_per_grade
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * The pill segmented control of the boards (rubric level mode, classes Add students): the selected segment in the amber
 * role (spec §10.1 tertiary container = rubricColors.warningContainer), outline borders, transparent inactive segments.
 *
 * The stock M3 control at every text size (#47 OQ-10 A′): M3 measures the label with the segment's full inner width, so
 * the check never narrows the label, and a word breaks only if it alone is wider than the segment. The check icon stays
 * at every size, so the selection never relies on colour alone
 * (amber on the sheet is 1.05:1 light / 1.84:1 dark, WCAG 1.4.11). The end radius is fixed at the one-line pill radius
 * ([minHeight] / 2) instead of 50 %: a label that wraps to two lines makes the segment taller, and a 50 % curve would
 * then cut into the last letters at 320 dp × 200 %; one-line segments keep the pill look. Every option keeps its
 * selected state and radio role for screen readers; [groupLabel] names the group.
 */
@Composable
fun AppSegmentedButtonRow(
    labels: ImmutableList<String>,
    selectedIndex: Int,
    onSelect: (index: Int) -> Unit,
    groupLabel: String,
    modifier: Modifier = Modifier,
    minHeight: Dp = 48.dp,
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth().semantics { contentDescription = groupLabel }) {
        labels.forEachIndexed { index, label ->
            SegmentedButton(
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = labels.size,
                    baseShape = RoundedCornerShape(minHeight / 2),
                ),
                colors = amberSegmentColors(),
                modifier = Modifier.weight(1f).heightIn(min = minHeight),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun amberSegmentColors(): SegmentedButtonColors = SegmentedButtonDefaults.colors(
    activeContainerColor = MaterialTheme.rubricColors.warningContainer,
    activeContentColor = MaterialTheme.rubricColors.onWarningContainer,
    activeBorderColor = MaterialTheme.colorScheme.outline,
    inactiveContainerColor = Color.Transparent,
    inactiveContentColor = MaterialTheme.colorScheme.onSurface,
    inactiveBorderColor = MaterialTheme.colorScheme.outline,
)

@Composable
private fun AppSegmentedButtonRowPreview(darkTheme: Boolean, selectedIndex: Int) = AppTheme(darkTheme = darkTheme) {
    val onePerGrade = stringResource(Res.string.rubric_levels_mode_one_per_grade)
    val custom = stringResource(Res.string.rubric_levels_mode_custom)
    val labels = remember(onePerGrade, custom) { persistentListOf(onePerGrade, custom) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        AppSegmentedButtonRow(
            labels = labels,
            selectedIndex = selectedIndex,
            onSelect = {},
            groupLabel = stringResource(Res.string.rubric_levels_mode_group_cd),
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun AppSegmentedButtonRowFirstLightPreview() = AppSegmentedButtonRowPreview(darkTheme = false, selectedIndex = 0)

@Preview(widthDp = 360)
@Composable
private fun AppSegmentedButtonRowSecondLightPreview() = AppSegmentedButtonRowPreview(darkTheme = false, selectedIndex = 1)

@Preview(widthDp = 360)
@Composable
private fun AppSegmentedButtonRowFirstDarkPreview() = AppSegmentedButtonRowPreview(darkTheme = true, selectedIndex = 0)

@Preview(widthDp = 360)
@Composable
private fun AppSegmentedButtonRowSecondDarkPreview() = AppSegmentedButtonRowPreview(darkTheme = true, selectedIndex = 1)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun AppSegmentedButtonRowFirstHugeLightPreview() = AppSegmentedButtonRowPreview(darkTheme = false, selectedIndex = 0)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun AppSegmentedButtonRowSecondHugeLightPreview() = AppSegmentedButtonRowPreview(darkTheme = false, selectedIndex = 1)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun AppSegmentedButtonRowFirstHugeDarkPreview() = AppSegmentedButtonRowPreview(darkTheme = true, selectedIndex = 0)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun AppSegmentedButtonRowSecondHugeDarkPreview() = AppSegmentedButtonRowPreview(darkTheme = true, selectedIndex = 1)
