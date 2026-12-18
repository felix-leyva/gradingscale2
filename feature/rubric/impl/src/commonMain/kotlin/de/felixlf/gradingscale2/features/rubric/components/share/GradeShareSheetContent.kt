package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_title
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val SHEET_CHART_SIZE = 200.dp

/**
 * Stateless phone sheet body (title + content), previewable unlike ModalBottomSheet itself. Gaps are painted in
 * surfaceContainerLow because that is the sheet's container colour.
 */
@Composable
internal fun GradeShareSheetContent(
    breakdown: GradeShareBreakdown,
    selection: GradeShareSelection,
    modifier: Modifier = Modifier,
    onSelect: (String?) -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
    ) {
        Text(
            text = stringResource(Res.string.rubric_share_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        GradeShareContent(
            breakdown = breakdown,
            selection = selection,
            gapColor = MaterialTheme.colorScheme.surfaceContainerLow,
            chartSize = SHEET_CHART_SIZE,
            onSelect = onSelect,
        )
    }
}

@Composable
private fun GradeShareSheetContentPreview(
    darkTheme: Boolean,
    state: GradeSharePreviewState,
) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        GradeShareSheetContent(breakdown = state.breakdown, selection = state.selection)
    }
}

@Preview(name = "Sheet Light", widthDp = 360, heightDp = 800)
@Composable
private fun GradeShareSheetContentLightPreview(
    @PreviewParameter(GradeSharePreviewStateProvider::class) state: GradeSharePreviewState,
) = GradeShareSheetContentPreview(darkTheme = false, state = state)

@Preview(name = "Sheet Dark", widthDp = 360, heightDp = 800)
@Composable
private fun GradeShareSheetContentDarkPreview(
    @PreviewParameter(GradeSharePreviewStateProvider::class) state: GradeSharePreviewState,
) = GradeShareSheetContentPreview(darkTheme = true, state = state)
