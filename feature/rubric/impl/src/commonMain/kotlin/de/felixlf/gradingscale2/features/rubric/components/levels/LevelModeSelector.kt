package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_mode_custom
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_mode_group_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_mode_one_per_grade
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val SEGMENT_MIN_HEIGHT = 48.dp

/** "One per grade" / "Custom levels" pill; the selected segment uses the amber warningContainer role (design). */
@Composable
internal fun LevelModeSelector(
    mode: LevelModeChoice,
    onSelect: (LevelModeChoice) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val groupLabel = stringResource(Res.string.rubric_levels_mode_group_cd)
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth().semantics { contentDescription = groupLabel }) {
        LevelModeChoice.entries.forEachIndexed { index, choice ->
            SegmentedButton(
                selected = choice == mode,
                onClick = { onSelect(choice) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = LevelModeChoice.entries.size,
                    baseShape = RoundedCornerShape(50),
                ),
                colors = segmentColors(),
                modifier = Modifier.weight(1f).heightIn(min = SEGMENT_MIN_HEIGHT),
            ) {
                Text(
                    text = stringResource(choice.labelRes()),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun segmentColors() = SegmentedButtonDefaults.colors(
    activeContainerColor = MaterialTheme.rubricColors.warningContainer,
    activeContentColor = MaterialTheme.rubricColors.onWarningContainer,
    activeBorderColor = MaterialTheme.colorScheme.outline,
    inactiveContainerColor = Color.Transparent,
    inactiveContentColor = MaterialTheme.colorScheme.onSurface,
    inactiveBorderColor = MaterialTheme.colorScheme.outline,
)

private fun LevelModeChoice.labelRes(): StringResource = when (this) {
    LevelModeChoice.OnePerGrade -> Res.string.rubric_levels_mode_one_per_grade
    LevelModeChoice.Custom -> Res.string.rubric_levels_mode_custom
}

@Composable
private fun LevelModeSelectorPreview(darkTheme: Boolean, mode: LevelModeChoice) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        LevelModeSelector(mode = mode, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 390)
@Composable
private fun LevelModeSelectorGradeLightPreview() = LevelModeSelectorPreview(darkTheme = false, mode = LevelModeChoice.OnePerGrade)

@Preview(widthDp = 390)
@Composable
private fun LevelModeSelectorCustomDarkPreview() = LevelModeSelectorPreview(darkTheme = true, mode = LevelModeChoice.Custom)
