package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_no_account
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

/**
 * The filters and the results, in one list: in a low window or with large text the filters must be able to scroll away.
 */
@Composable
internal fun SharedListPane(
    state: SharedScreenState,
    layout: AdaptiveLayout,
    callbacks: SharedScreenCallbacks,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val side = if (layout == AdaptiveLayout.Desktop) 0.dp else 16.dp
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(start = side, end = side, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "filters") { SharedFilters(state, layout, callbacks) }
        when (state.part) {
            ImportPart.GradeScales -> officialSection(state.official, callbacks)
            ImportPart.Rubrics -> exampleSection(state.examples, callbacks)
        }
        sharedSection(state, callbacks)
        item(key = "note") {
            Text(
                text = stringResource(Res.string.shared_no_account),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item(key = "links") { SharedLinks(callbacks.onSharingRules, callbacks.onHiddenAndBlocked, state.shared.moderation.size) }
    }
}
