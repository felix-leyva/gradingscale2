package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews

/**
 * Stateless body shared by every container: pie stacked above the legend (OQ-9). [caption] (wizard review and preview
 * aside) sits between them, as on the boards.
 */
@Composable
internal fun GradeShareContent(
    breakdown: GradeShareBreakdown,
    selection: GradeShareSelection,
    gapColor: Color,
    modifier: Modifier = Modifier,
    chartSize: Dp = 200.dp,
    onSelect: (String?) -> Unit = {},
    caption: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        GradeSharePieChart(
            breakdown = breakdown,
            selection = selection,
            gapColor = gapColor,
            chartSize = chartSize,
            onSliceClick = { sliceId -> onSelect(selection.toggle(sliceId)) },
        )
        caption?.invoke()
        GradeShareLegend(
            breakdown = breakdown,
            selection = selection,
            onRowClick = { rowId -> onSelect(selection.toggle(rowId)) },
        )
    }
}

@Composable
private fun GradeShareContentPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    val background = MaterialTheme.colorScheme.surfaceContainerLow
    Surface(modifier = Modifier.fillMaxSize(), color = background) {
        GradeShareContent(
            breakdown = GradeSharePreviewData.oralExam,
            selection = GradeShareSelection.resolve(GradeSharePreviewData.oralExam, "grammar"),
            gapColor = background,
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 560.dp),
        )
    }
}

@FormFactorPreviews
@Composable
private fun GradeShareContentLightPreview() = GradeShareContentPreview(darkTheme = false)

@FormFactorPreviews
@Composable
private fun GradeShareContentDarkPreview() = GradeShareContentPreview(darkTheme = true)
