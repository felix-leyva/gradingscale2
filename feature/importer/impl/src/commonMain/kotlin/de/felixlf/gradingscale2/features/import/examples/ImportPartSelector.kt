package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSegmentedButtonRow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** What a segment takes beside its label: the check, the space after it and the padding on both sides. */
private val SEGMENT_CHROME = 50.dp

/**
 * The segmented control of the app, or one option below the other where a word would be wider than its segment and break in
 * the middle, as a long German one does with large text on a narrow phone. [segmentChrome] is what of a segment its label
 * must leave free; by default the check keeps its place beside the label.
 */
@Composable
internal fun ImportPartSelector(
    labels: ImmutableList<String>,
    selectedIndex: Int,
    onSelect: (index: Int) -> Unit,
    groupLabel: String,
    modifier: Modifier = Modifier,
    segmentChrome: Dp = SEGMENT_CHROME,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (longestWordWidth(labels) <= maxWidth / labels.size - segmentChrome) {
            AppSegmentedButtonRow(labels = labels, selectedIndex = selectedIndex, onSelect = onSelect, groupLabel = groupLabel)
        } else {
            StackedOptions(labels, selectedIndex, onSelect, groupLabel)
        }
    }
}

@Composable
private fun longestWordWidth(labels: ImmutableList<String>): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val widest = labels.flatMap { it.split(' ') }.maxOf { measurer.measure(it, style).size.width }
    return with(LocalDensity.current) { widest.toDp() }
}

@Composable
private fun StackedOptions(labels: ImmutableList<String>, selectedIndex: Int, onSelect: (index: Int) -> Unit, groupLabel: String) {
    Column(Modifier.selectableGroup().semantics { contentDescription = groupLabel }) {
        labels.forEachIndexed { index, label ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(selected = index == selectedIndex, role = Role.RadioButton, onClick = { onSelect(index) }),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = index == selectedIndex, onClick = null)
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ImportPartSelectorPreview() = AppTheme {
    Surface {
        ImportPartSelector(persistentListOf("Notenschlüssel", "Raster"), selectedIndex = 1, onSelect = {}, groupLabel = "")
    }
}

@Preview(widthDp = 390)
@Composable
private fun ImportPartSelectorSegmentedPreview() = ImportPartSelectorPreview()

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ImportPartSelectorStackedPreview() = ImportPartSelectorPreview()
