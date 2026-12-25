package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_center_final_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_main_count
import de.felixlf.gradingscale2.entities.rubric.CriterionShare
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val WHOLE_GRADE = 1.0

/** The hole has fixed geometry; the legend repeats the name and the share at full scale (A26). */
private const val CENTER_MAX_FONT_SCALE = 1.3f

// The fixed captions may get smaller than a name: a name that is still too long at a readable size ends with an ellipsis.
private val CAPTION_MIN_SIZE = 7.dp
private val NAME_MIN_SIZE = 8.dp

// How the lines share the height of the label.
private const val CAPTION_WEIGHT = 1f
private const val NAME_WEIGHT = 2f
private const val VALUE_WEIGHT = 1.4f

/**
 * Centre of the pie: the selected criterion's name and share, or "Final grade 100 % · N main criteria".
 * The default stays "100 %" even over an all-zero (empty) circle because it describes the final grade, not the
 * weights (OQ-8). A polite live region announces selection changes to screen readers. Text growth is capped at
 * [CENTER_MAX_FONT_SCALE] like the weights donut readout, and each line gets smaller until it fits the size that
 * [modifier] must set.
 */
@Composable
internal fun GradeShareCenterLabel(
    breakdown: GradeShareBreakdown,
    selection: GradeShareSelection,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.Center,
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
private fun ColumnScope.DefaultCenterText(mainCount: Int) {
    CenterCaption(text = stringResource(Res.string.rubric_share_center_final_grade))
    CenterValue(text = gradeSharePercentText(WHOLE_GRADE))
    CenterCaption(text = pluralStringResource(Res.plurals.rubric_share_main_count, mainCount, mainCount))
}

@Composable
private fun ColumnScope.SelectedCenterText(selected: CriterionShare) {
    CenterCaption(text = nameOrMissing(selected.name), weight = NAME_WEIGHT, minSize = NAME_MIN_SIZE, maxLines = 2)
    CenterValue(text = gradeSharePercentText(selected.shareOfTotal))
}

@Composable
private fun ColumnScope.CenterCaption(
    text: String,
    weight: Float = CAPTION_WEIGHT,
    minSize: Dp = CAPTION_MIN_SIZE,
    maxLines: Int = 1,
) = CenterLine(
    text = text,
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    weight = weight,
    minSize = minSize,
    maxLines = maxLines,
)

@Composable
private fun ColumnScope.CenterValue(text: String) = CenterLine(
    text = text,
    style = MaterialTheme.typography.titleLarge,
    color = MaterialTheme.colorScheme.onSurface,
    weight = VALUE_WEIGHT,
    minSize = CAPTION_MIN_SIZE,
    maxLines = 1,
)

@Composable
private fun ColumnScope.CenterLine(
    text: String,
    style: TextStyle,
    color: Color,
    weight: Float,
    minSize: Dp,
    maxLines: Int,
) = Text(
    text = text,
    modifier = Modifier.weight(weight, fill = false),
    color = color,
    autoSize = FitToBoundsTextAutoSize(minSize, maxFontSize = style.fontSize, maxFontScale = CENTER_MAX_FONT_SCALE),
    // Sizes in sp would not shrink with the text.
    style = style.copy(lineHeight = 1.15.em, letterSpacing = 0.em),
    textAlign = TextAlign.Center,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun GradeShareCenterLabelPreview(
    darkTheme: Boolean,
    selectedId: String?,
) = AppTheme(darkTheme = darkTheme) {
    Surface {
        GradeShareCenterLabel(
            breakdown = GradeSharePreviewData.oralExam,
            selection = GradeShareSelection.resolve(GradeSharePreviewData.oralExam, selectedId),
            modifier = Modifier.size(width = 78.dp, height = 58.dp),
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
