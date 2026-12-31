package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.country_field_label
import de.felixlf.gradingscale2.core.ui.resources.shared_part_group
import de.felixlf.gradingscale2.core.ui.resources.shared_part_rubrics
import de.felixlf.gradingscale2.core.ui.resources.shared_part_scales
import de.felixlf.gradingscale2.core.ui.resources.shared_search_rubrics
import de.felixlf.gradingscale2.core.ui.resources.shared_search_rubrics_hint
import de.felixlf.gradingscale2.core.ui.resources.shared_search_scales
import de.felixlf.gradingscale2.core.ui.resources.shared_search_scales_hint
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.features.import.examples.ImportPartSelector
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextField
import de.felixlf.gradingscale2.uicomponents.country.CountrySelector
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** The padding M3 gives a segment on both sides: a word breaks only if it is wider than what is left of the segment. */
private val SEGMENT_PADDING = 24.dp

/** The part, then the country first, then the text: stacked on a phone, country and text side by side when wide. */
@Composable
internal fun SharedFilters(
    state: SharedScreenState,
    layout: AdaptiveLayout,
    callbacks: SharedScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PartSelector(state.part, callbacks.onSelectPart)
        if (layout == AdaptiveLayout.Desktop) {
            // By the fields, also when one label takes two lines.
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                CountryFilterField(state, callbacks, Modifier.weight(1f))
                SearchField(state, callbacks, Modifier.weight(1f))
            }
        } else {
            CountryFilterField(state, callbacks)
            SearchField(state, callbacks)
        }
    }
}

@Composable
private fun PartSelector(part: ImportPart, onSelectPart: (ImportPart) -> Unit) {
    val scales = stringResource(Res.string.shared_part_scales)
    val rubrics = stringResource(Res.string.shared_part_rubrics)
    ImportPartSelector(
        labels = remember(scales, rubrics) { persistentListOf(scales, rubrics) },
        selectedIndex = part.ordinal,
        onSelect = { onSelectPart(ImportPart.entries[it]) },
        groupLabel = stringResource(Res.string.shared_part_group),
        segmentChrome = SEGMENT_PADDING,
    )
}

@Composable
private fun CountryFilterField(state: SharedScreenState, callbacks: SharedScreenCallbacks, modifier: Modifier = Modifier) {
    CountrySelector(
        selectedCode = state.country,
        onSelectCountry = callbacks.onSelectCountry,
        label = stringResource(Res.string.country_field_label),
        modifier = modifier,
    )
}

@Composable
private fun SearchField(state: SharedScreenState, callbacks: SharedScreenCallbacks, modifier: Modifier = Modifier) {
    val isRubrics = state.part == ImportPart.Rubrics
    LabeledTextField(
        value = state.shared.query,
        onValueChange = { callbacks.onCommand(SharedImportCommand.Search(it)) },
        label = stringResource(if (isRubrics) Res.string.shared_search_rubrics else Res.string.shared_search_scales),
        placeholder = stringResource(
            if (isRubrics) Res.string.shared_search_rubrics_hint else Res.string.shared_search_scales_hint,
        ),
        modifier = modifier,
    )
}
