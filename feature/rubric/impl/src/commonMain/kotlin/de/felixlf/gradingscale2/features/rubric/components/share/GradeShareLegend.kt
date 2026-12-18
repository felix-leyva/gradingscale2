package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/** Legend in reading order (each main, then its own subs); a plain Column because the list is small and bounded. */
@Composable
internal fun GradeShareLegend(
    breakdown: GradeShareBreakdown,
    selection: GradeShareSelection,
    modifier: Modifier = Modifier,
    onRowClick: (String) -> Unit = {},
) {
    val rubricColors = MaterialTheme.rubricColors
    Column(modifier = modifier.fillMaxWidth()) {
        breakdown.orderedShares.forEach { share ->
            key(share.id) {
                GradeShareLegendRow(
                    share = share,
                    swatchColor = rubricColors.shareColor(share),
                    isSelected = share.id == selection.selected?.id,
                    isEmphasized = selection.isEmphasized(share),
                    onClick = { onRowClick(share.id) },
                )
            }
        }
    }
}

@Composable
private fun GradeShareLegendPreview(
    darkTheme: Boolean,
    selectedId: String? = null,
) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        GradeShareLegend(
            breakdown = GradeSharePreviewData.oralExam,
            selection = GradeShareSelection.resolve(GradeSharePreviewData.oralExam, selectedId),
        )
    }
}

@Preview(name = "Legend Light", widthDp = 360)
@Composable
private fun GradeShareLegendLightPreview() = GradeShareLegendPreview(darkTheme = false)

@Preview(name = "Legend Selected Main Dark", widthDp = 360)
@Composable
private fun GradeShareLegendSelectedMainPreview() = GradeShareLegendPreview(darkTheme = true, selectedId = "vocab")
