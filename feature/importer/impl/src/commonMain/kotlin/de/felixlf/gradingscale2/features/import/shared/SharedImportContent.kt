package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_import_title
import de.felixlf.gradingscale2.core.ui.resources.shared_preview_hint
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.entities.features.shared.SharedListState
import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.ListTopBar
import org.jetbrains.compose.resources.stringResource

/** On a wide window the list and the preview are side by side; on a phone the preview covers the list. */
@Composable
internal fun SharedImportContent(
    state: SharedScreenState,
    layout: AdaptiveLayout,
    callbacks: SharedScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    // Here, so that the list is where it was when the preview closes.
    val listState = rememberLazyListState()
    val preview = state.shared.preview
    // The list already knows the name, so a preview that loads or fails still says what it is about.
    val entryName = state.shared.entryName()
    Column(modifier = modifier.fillMaxSize()) {
        if (layout == AdaptiveLayout.Desktop) {
            ListTopBar(title = stringResource(Res.string.shared_import_title), layout = layout)
            Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                SharedListPane(state, layout, callbacks, listState, Modifier.weight(1f).widthIn(max = 520.dp))
                PreviewCard(preview, entryName, layout, callbacks, Modifier.weight(1.2f).fillMaxHeight().padding(vertical = 16.dp))
            }
        } else if (preview is SharedPreviewState.Open) {
            SharedPreviewPane(preview, layout, callbacks.onCommand, Modifier.fillMaxSize(), entryName)
        } else {
            ListTopBar(title = stringResource(Res.string.shared_import_title), layout = layout)
            SharedListPane(state, layout, callbacks, listState, Modifier.fillMaxSize())
        }
    }
}

private fun SharedImportUIState.entryName(): String? {
    val id = (preview as? SharedPreviewState.Open)?.id ?: return null
    return (list as? SharedListState.Results)?.entries?.firstOrNull { it.id == id }?.name
}

@Composable
private fun PreviewCard(
    preview: SharedPreviewState,
    entryName: String?,
    layout: AdaptiveLayout,
    callbacks: SharedScreenCallbacks,
    modifier: Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (preview is SharedPreviewState.Open) {
            SharedPreviewPane(preview, layout, callbacks.onCommand, Modifier.fillMaxSize(), entryName)
        } else {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(Res.string.shared_preview_hint),
                    modifier = Modifier.padding(24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
