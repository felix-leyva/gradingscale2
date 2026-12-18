package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_close
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_title
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val DIALOG_CHART_SIZE = 240.dp

/** Caps the dialog because the platform default width is too narrow for a 240 dp pie plus legend. */
private val DIALOG_MAX_WIDTH = 640.dp

/** Stateless desktop dialog body (title + content + Close) on surfaceContainerHigh, which is also the gap colour. */
@Composable
internal fun GradeShareDialogContent(
    breakdown: GradeShareBreakdown,
    selection: GradeShareSelection,
    modifier: Modifier = Modifier,
    onSelect: (String?) -> Unit = {},
    onDismiss: () -> Unit = {},
) {
    val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    Surface(
        modifier = modifier.widthIn(max = DIALOG_MAX_WIDTH),
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
            Text(
                text = stringResource(Res.string.rubric_share_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 16.dp),
            )
            GradeShareContent(
                breakdown = breakdown,
                selection = selection,
                gapColor = containerColor,
                chartSize = DIALOG_CHART_SIZE,
                onSelect = onSelect,
            )
            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(Res.string.rubric_share_close))
                }
            }
        }
    }
}

@Composable
private fun GradeShareDialogContentPreview(
    darkTheme: Boolean,
    state: GradeSharePreviewState,
) = AppTheme(darkTheme = darkTheme) {
    Box(modifier = Modifier.padding(24.dp)) {
        GradeShareDialogContent(breakdown = state.breakdown, selection = state.selection)
    }
}

@Preview(name = "Dialog Light", widthDp = 720, heightDp = 900)
@Composable
private fun GradeShareDialogContentLightPreview(
    @PreviewParameter(GradeSharePreviewStateProvider::class) state: GradeSharePreviewState,
) = GradeShareDialogContentPreview(darkTheme = false, state = state)

@Preview(name = "Dialog Dark", widthDp = 720, heightDp = 900)
@Composable
private fun GradeShareDialogContentDarkPreview(
    @PreviewParameter(GradeSharePreviewStateProvider::class) state: GradeSharePreviewState,
) = GradeShareDialogContentPreview(darkTheme = true, state = state)
