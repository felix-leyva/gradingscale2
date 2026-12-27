package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.report_action
import de.felixlf.gradingscale2.core.ui.resources.shared_back
import de.felixlf.gradingscale2.core.ui.resources.shared_context_rubric
import de.felixlf.gradingscale2.core.ui.resources.shared_context_scale
import de.felixlf.gradingscale2.core.ui.resources.shared_descriptors
import de.felixlf.gradingscale2.core.ui.resources.shared_months
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.entities.features.shared.SharedPreview
import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.TitleWithContext
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** The preview of one item, read only: its header with the way back, and what it holds or why it cannot be shown. */
@Composable
internal fun SharedPreviewPane(
    state: SharedPreviewState.Open,
    layout: AdaptiveLayout,
    callbacks: SharedScreenCallbacks,
    modifier: Modifier = Modifier,
    entryName: String? = null,
) {
    val onCommand = callbacks.onCommand
    Column(modifier = modifier) {
        PreviewHeader(
            state = state,
            entryName = entryName,
            layout = layout,
            onBack = { onCommand(SharedImportCommand.Close) },
            onReport = callbacks.onReport?.let { report -> { report(state.id) } },
        )
        HorizontalDivider()
        when (state) {
            is SharedPreviewState.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            is SharedPreviewState.Failed -> SharedMessage(
                text = state.error.message(),
                onRetry = { onCommand(SharedImportCommand.RetryPreview) }.takeIf { state.error.canRetry() },
            )

            is SharedPreviewState.Shown -> if (state.showsDescriptors && state.preview is SharedPreview.Rubric) {
                SharedDescriptorList(state.preview.descriptors)
            } else {
                SharedPreviewBody(
                    preview = state.preview,
                    copy = state.copy,
                    onOpenDescriptors = { onCommand(SharedImportCommand.OpenDescriptors) },
                    modifier = Modifier.weight(1f),
                )
                state.copy?.let { SharedImportBar(it, state.preview.country, callbacks) }
            }
        }
    }
}

@Composable
private fun PreviewHeader(
    state: SharedPreviewState.Open,
    entryName: String?,
    layout: AdaptiveLayout,
    onBack: () -> Unit,
    onReport: (() -> Unit)?,
) {
    val shown = state as? SharedPreviewState.Shown
    val showsDescriptors = shown?.showsDescriptors == true
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.shared_back))
        }
        TitleWithContext(
            title = if (showsDescriptors) stringResource(Res.string.shared_descriptors) else shown?.preview?.name ?: entryName,
            context = shown?.preview?.let { if (showsDescriptors) it.name else it.context() },
            layout = layout,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        // Only for what can be seen: a preview which loads or failed offers nothing to judge.
        if (onReport != null && shown != null) ReportButton(layout, onReport)
    }
}

/** A flag on a phone, where the header is narrow; with its word on a wide window. */
@Composable
private fun ReportButton(layout: AdaptiveLayout, onClick: () -> Unit) {
    val label = stringResource(Res.string.report_action)
    if (layout == AdaptiveLayout.Desktop) {
        TextButton(onClick = onClick) {
            Icon(Icons.Outlined.Flag, contentDescription = null)
            Text(label, Modifier.padding(start = 8.dp))
        }
    } else {
        IconButton(onClick = onClick) {
            Icon(Icons.Outlined.Flag, contentDescription = label)
        }
    }
}

@Composable
private fun SharedPreview.context(): String {
    val months = stringArrayResource(Res.array.shared_months)
    val date = months.takeIf { it.isNotEmpty() }?.let { monthAndYear(createdAt, it) }.orEmpty()
    return when (this) {
        is SharedPreview.Scale -> stringResource(Res.string.shared_context_scale, date)
        is SharedPreview.Rubric -> stringResource(Res.string.shared_context_rubric, date)
    }
}
