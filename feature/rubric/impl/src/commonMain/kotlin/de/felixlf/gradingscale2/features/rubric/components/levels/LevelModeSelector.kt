package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_mode_custom
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_mode_group_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_mode_one_per_grade
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSegmentedButtonRow
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** "One per grade" / "Custom levels" pill: the shared amber segmented control, labels in LevelModeChoice order. */
@Composable
internal fun LevelModeSelector(
    mode: LevelModeChoice,
    onSelect: (LevelModeChoice) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val onePerGrade = stringResource(Res.string.rubric_levels_mode_one_per_grade)
    val custom = stringResource(Res.string.rubric_levels_mode_custom)
    val labels = remember(onePerGrade, custom) { persistentListOf(onePerGrade, custom) }
    AppSegmentedButtonRow(
        labels = labels,
        selectedIndex = mode.ordinal,
        onSelect = { index -> onSelect(LevelModeChoice.entries[index]) },
        groupLabel = stringResource(Res.string.rubric_levels_mode_group_cd),
        modifier = modifier,
    )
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
