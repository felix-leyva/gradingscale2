package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_center_final_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_main_count
import de.felixlf.gradingscale2.entities.rubric.CriterionShare
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.features.rubric.components.cappedFontScaleFactor
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val WHOLE_GRADE = 1.0

/** The hole has fixed geometry; beyond this the name breaks mid-word. The legend repeats it at full scale (A26). */
private const val CENTER_MAX_FONT_SCALE = 1.3f

/**
 * Centre of the pie: the selected criterion's name and share, or "Final grade 100 % · N main criteria".
 * The default stays "100 %" even over an all-zero (empty) circle because it describes the final grade, not the
 * weights (OQ-8). A polite live region announces selection changes to screen readers. Text growth is capped at
 * [CENTER_MAX_FONT_SCALE] like the weights donut readout.
 */
@Composable
internal fun GradeShareCenterLabel(
    breakdown: GradeShareBreakdown,
    selection: GradeShareSelection,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val selected = selection.selected
        if (selected == null) {
            DefaultCenterText(mainCount = breakdown.mains.size)
        } else {
            SelectedCenterText(selected = selected)
        }
    }
}

@Composable
private fun DefaultCenterText(mainCount: Int) {
    CenterCaption(text = stringResource(Res.string.rubric_share_center_final_grade))
    CenterValue(text = gradeSharePercentText(WHOLE_GRADE))
    CenterCaption(text = pluralStringResource(Res.plurals.rubric_share_main_count, mainCount, mainCount))
}

@Composable
private fun SelectedCenterText(selected: CriterionShare) {
    CenterCaption(text = nameOrMissing(selected.name), maxLines = 2)
    CenterValue(text = gradeSharePercentText(selected.shareOfTotal))
}

@Composable
private fun CenterCaption(
    text: String,
    maxLines: Int = 1,
) = Text(
    text = text,
    style = MaterialTheme.typography.labelMedium.cappedToCenter(),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun CenterValue(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.titleLarge.cappedToCenter(),
    color = MaterialTheme.colorScheme.onSurface,
    textAlign = TextAlign.Center,
    maxLines = 1,
)

@Composable
private fun TextStyle.cappedToCenter(): TextStyle {
    val factor = cappedFontScaleFactor(CENTER_MAX_FONT_SCALE)
    return copy(fontSize = fontSize * factor, lineHeight = lineHeight * factor)
}

@Composable
private fun GradeShareCenterLabelPreview(
    darkTheme: Boolean,
    selectedId: String?,
) = AppTheme(darkTheme = darkTheme) {
    Surface {
        GradeShareCenterLabel(
            breakdown = GradeSharePreviewData.oralExam,
            selection = GradeShareSelection.resolve(GradeSharePreviewData.oralExam, selectedId),
        )
    }
}

@Preview(name = "Centre Default Light")
@Composable
private fun GradeShareCenterLabelDefaultPreview() = GradeShareCenterLabelPreview(darkTheme = false, selectedId = null)

@Preview(name = "Centre Selected Dark")
@Composable
private fun GradeShareCenterLabelSelectedPreview() = GradeShareCenterLabelPreview(darkTheme = true, selectedId = "structure")

@Preview(name = "Centre Selected Huge Font", fontScale = 2f)
@Composable
private fun GradeShareCenterLabelHugeFontPreview() = GradeShareCenterLabelPreview(darkTheme = false, selectedId = "structure")
