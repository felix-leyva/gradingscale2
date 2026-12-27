package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_section_official
import org.jetbrains.compose.resources.stringResource

/** Nothing at all when the catalogue has nothing for the filter, so that no empty heading is left. */
internal fun LazyListScope.officialSection(state: OfficialListState, callbacks: SharedScreenCallbacks) {
    val error = state.error
    if (state.scales.isEmpty() && !state.isLoading && error == null) return
    item(key = "official") { SharedSectionTitle(stringResource(Res.string.shared_section_official)) }
    if (error != null) {
        item(key = "official-error") { SharedMessage(stringResource(error), onRetry = callbacks.onRetryOfficial) }
    }
    if (state.isLoading) {
        item(key = "official-loading") {
            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
    }
    items(state.scales, key = { "official-${it.country}-${it.name}" }) { scale ->
        OfficialScaleRow(name = scale.name, onClick = { callbacks.onOpenOfficial(scale) })
    }
}
