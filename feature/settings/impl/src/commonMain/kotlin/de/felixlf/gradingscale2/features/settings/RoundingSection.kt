package de.felixlf.gradingscale2.features.settings

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.settings_rounding_example
import de.felixlf.gradingscale2.core.ui.resources.settings_rounding_note
import de.felixlf.gradingscale2.core.ui.resources.settings_rounding_one
import de.felixlf.gradingscale2.core.ui.resources.settings_rounding_title
import de.felixlf.gradingscale2.core.ui.resources.settings_rounding_two
import de.felixlf.gradingscale2.core.ui.resources.settings_rounding_whole
import de.felixlf.gradingscale2.entities.features.settings.RoundingExample
import de.felixlf.gradingscale2.entities.features.settings.SettingsCommand
import de.felixlf.gradingscale2.entities.features.settings.SettingsUIState
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSegmentedButtonRow
import de.felixlf.gradingscale2.utils.localizedDecimals
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/** How many decimals the numbers beside a grade have, with an example and the promise that no grade depends on it. */
@Composable
internal fun RoundingSection(uiState: SettingsUIState, modifier: Modifier = Modifier, onCommand: (SettingsCommand) -> Unit = {}) {
    val title = stringResource(Res.string.settings_rounding_title)
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
        )
        DecimalsChoice(
            selected = uiState.decimals,
            groupLabel = title,
            onSelect = { onCommand(SettingsCommand.ChooseDecimals(it)) },
        )
        Text(
            text = "${exampleText(uiState.roundingExample)} ${noteText(uiState.roundingExample)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

/** Three segments, or radio rows where a label would break inside a word or run into the edge: large text, small phones. */
@Composable
private fun DecimalsChoice(selected: ShownDecimals?, groupLabel: String, onSelect: (ShownDecimals) -> Unit) {
    val labels = ShownDecimals.entries.map { labelOf(it) }.toImmutableList()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (fitsInSegments(labels, segmentWidth = maxWidth / labels.size)) {
            AppSegmentedButtonRow(
                labels = labels,
                selectedIndex = ShownDecimals.entries.indexOf(selected),
                onSelect = { index -> onSelect(ShownDecimals.entries[index]) },
                groupLabel = groupLabel,
            )
        } else {
            Column(Modifier.selectableGroup().semantics { contentDescription = groupLabel }) {
                ShownDecimals.entries.forEachIndexed { index, option ->
                    SettingsRadioRow(label = labels[index], isSelected = option == selected, onSelect = { onSelect(option) })
                }
            }
        }
    }
}

@Composable
private fun fitsInSegments(labels: ImmutableList<String>, segmentWidth: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val widestLabel = labels.maxOf { measurer.measure(it, style, softWrap = false).size.width }
    return with(LocalDensity.current) { widestLabel.toDp() } + CHECK_AND_EDGE_WIDTH <= segmentWidth
}

/** The check of a selected segment with its gap (18 + 8), and a little air at the edges. */
private val CHECK_AND_EDGE_WIDTH = 34.dp

@Composable
private fun labelOf(option: ShownDecimals): String = stringResource(
    when (option) {
        ShownDecimals.Whole -> Res.string.settings_rounding_whole
        ShownDecimals.One -> Res.string.settings_rounding_one
        ShownDecimals.Two -> Res.string.settings_rounding_two
    },
)

@Composable
private fun exampleText(example: RoundingExample): String = stringResource(
    Res.string.settings_rounding_example,
    example.pointsText,
    example.totalPointsText,
    example.percentText.localizedDecimals(),
)

@Composable
private fun noteText(example: RoundingExample): String = stringResource(
    Res.string.settings_rounding_note,
    example.nextGradeText,
    example.belowNextText.localizedDecimals(),
)

@Composable
private fun RoundingSectionPreview(darkTheme: Boolean, decimals: ShownDecimals) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        RoundingSection(settingsPreviewState(decimals = decimals), modifier = Modifier.padding(24.dp))
    }
}

@Preview(widthDp = 390)
@Composable
private fun RoundingSectionLightPreview() = RoundingSectionPreview(darkTheme = false, ShownDecimals.Two)

@Preview(widthDp = 390)
@Composable
private fun RoundingSectionDarkPreview() = RoundingSectionPreview(darkTheme = true, ShownDecimals.Whole)

@Preview(widthDp = 320, fontScale = 2f, locale = "de")
@Composable
private fun RoundingSectionHugeFontPreview() = RoundingSectionPreview(darkTheme = false, ShownDecimals.One)
