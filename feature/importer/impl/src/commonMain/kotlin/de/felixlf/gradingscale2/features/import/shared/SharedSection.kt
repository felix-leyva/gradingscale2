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
import de.felixlf.gradingscale2.core.ui.resources.shared_choose_country
import de.felixlf.gradingscale2.core.ui.resources.shared_empty
import de.felixlf.gradingscale2.core.ui.resources.shared_nothing_found
import de.felixlf.gradingscale2.core.ui.resources.shared_rubric_count
import de.felixlf.gradingscale2.core.ui.resources.shared_section_teachers
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.entities.features.shared.SharedListState
import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What teachers shared, or why nothing of it is shown. */
internal fun LazyListScope.sharedSection(state: SharedScreenState, callbacks: SharedScreenCallbacks) {
    when (val list = state.shared.list) {
        SharedListState.NoCountry -> item(key = "shared-message") {
            SharedMessage(stringResource(Res.string.shared_choose_country))
        }

        SharedListState.Loading -> item(key = "shared-loading") {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }

        is SharedListState.Failed -> item(key = "shared-message") {
            SharedMessage(
                text = list.error.message(),
                onRetry = { callbacks.onCommand(SharedImportCommand.RetryList) }.takeIf { list.error.canRetry() },
            )
        }

        is SharedListState.Results -> results(list, state, callbacks)
    }
}

private fun LazyListScope.results(list: SharedListState.Results, state: SharedScreenState, callbacks: SharedScreenCallbacks) {
    if (list.entries.isEmpty() && list.hiddenCount > 0) {
        // Neither "Nothing found" nor "Nothing shared yet" would be true.
        hiddenLine(list)
        return
    }
    if (list.entries.isEmpty()) {
        val isSearch = state.shared.query.isNotBlank()
        // "Nothing found" only if the official scales have nothing either.
        val official = state.official
        val officialMayHaveSome = official.scales.isNotEmpty() || official.isLoading || official.error != null
        if (isSearch && state.part == ImportPart.GradeScales && officialMayHaveSome) return
        item(key = "shared-message") {
            SharedMessage(stringResource(if (isSearch) Res.string.shared_nothing_found else Res.string.shared_empty))
        }
        return
    }
    item(key = "shared-title") {
        SharedSectionTitle(
            if (state.part == ImportPart.Rubrics) {
                pluralStringResource(Res.plurals.shared_rubric_count, list.entries.size, list.entries.size)
            } else {
                stringResource(Res.string.shared_section_teachers)
            },
        )
    }
    if (list.hiddenCount > 0) hiddenLine(list)
    // A row which waits for the sharing rules is marked as the tapped one.
    val selected = state.shared.awaitingRules ?: (state.shared.preview as? SharedPreviewState.Open)?.id
    items(list.entries, key = { it.id.value }) { entry ->
        SharedEntryRow(entry, isSelected = entry.id == selected, onClick = { callbacks.onCommand(SharedImportCommand.Open(entry.id)) })
    }
}

private fun LazyListScope.hiddenLine(list: SharedListState.Results) = item(key = "shared-hidden") { SharedHiddenLine(list.hiddenCount) }
