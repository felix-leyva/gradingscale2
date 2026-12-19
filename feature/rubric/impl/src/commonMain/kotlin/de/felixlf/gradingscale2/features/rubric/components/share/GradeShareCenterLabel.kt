package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.takeOrElse
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_center_final_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_main_count
import de.felixlf.gradingscale2.entities.rubric.CriterionShare
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val WHOLE_GRADE = 1.0

// Text box inside the hole: its corners sit at ~0.49 of the hole diameter from the centre, so text stays inside the
// inner ring while the line boxes' built-in padding keeps glyphs visibly clear of it.
private const val TEXT_BOX_WIDTH_FRACTION = 0.78f
private const val TEXT_BOX_HEIGHT_FRACTION = 0.58f

// Each line gets at most its weighted share of the box to auto-size into; unfilled (fill = false) so short lines
// shrink-wrap and the column can centre the block vertically.
private const val CAPTION_WEIGHT = 1f
private const val NAME_WEIGHT = 2f
private const val VALUE_WEIGHT = 1.4f

// Floors at font scale 1.0. Fixed captions may shrink further than names: they are always the same short strings,
// while a user-typed name that is still too long at a readable size should ellipsize instead.
private val CAPTION_MIN_FONT_SIZE = 7.sp
private val NAME_MIN_FONT_SIZE = 8.sp
private val FONT_SIZE_STEP = 0.5.sp

// Scales with the auto-sized font; an sp line height would stay at the theme value and never fit a small slot.
private val LINE_HEIGHT = 1.15.em

/**
 * Centre of the pie: the selected criterion's name and share, or "Final grade 100 % · N main criteria".
 * Text auto-sizes down from the theme styles because the hole is only half the pie's radius: at the inline size
 * (160 dp) fixed styles would ellipsize the default captions or clip the "%". The default stays "100 %" even over an
 * all-zero (empty) circle because it describes the final grade, not the weights (OQ-8). A polite live region
 * announces selection changes to screen readers.
 */
@Composable
internal fun GradeShareCenterLabel(
    breakdown: GradeShareBreakdown,
    selection: GradeShareSelection,
    holeDiameter: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .size(width = holeDiameter * TEXT_BOX_WIDTH_FRACTION, height = holeDiameter * TEXT_BOX_HEIGHT_FRACTION)
            .semantics { liveRegion = LiveRegionMode.Polite },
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
    CenterCaption(text = stringResource(Res.string.rubric_share_center_final_grade), weight = CAPTION_WEIGHT)
    CenterValue(text = gradeSharePercentText(WHOLE_GRADE))
    CenterCaption(text = pluralStringResource(Res.plurals.rubric_share_main_count, mainCount, mainCount), weight = CAPTION_WEIGHT)
}

@Composable
private fun ColumnScope.SelectedCenterText(selected: CriterionShare) {
    CenterCaption(
        text = gradeShareDisplayName(selected.name),
        weight = NAME_WEIGHT,
        maxLines = 2,
        minFontSize = NAME_MIN_FONT_SIZE,
    )
    CenterValue(text = gradeSharePercentText(selected.shareOfTotal))
}

@Composable
private fun ColumnScope.CenterCaption(
    text: String,
    weight: Float,
    maxLines: Int = 1,
    minFontSize: TextUnit = CAPTION_MIN_FONT_SIZE,
) = AutoSizedLine(
    text = text,
    style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
    weight = weight,
    maxLines = maxLines,
    minFontSize = minFontSize,
)

@Composable
private fun ColumnScope.CenterValue(text: String) = AutoSizedLine(
    text = text,
    style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface),
    weight = VALUE_WEIGHT,
    maxLines = 1,
    minFontSize = CAPTION_MIN_FONT_SIZE,
)

/**
 * Largest font up to [style]'s size that fits the slot; ellipsis only once even the minimum size overflows.
 * The floor is divided by the font scale because the hole is fixed in dp: a 2.0x scale would otherwise double the
 * floor and ellipsize "Final grade". Large-font users get the full-size legend and the accessible summary instead.
 */
@Composable
private fun ColumnScope.AutoSizedLine(
    text: String,
    style: TextStyle,
    weight: Float,
    maxLines: Int,
    minFontSize: TextUnit,
) {
    val scaledMinFontSize = (minFontSize.value / LocalDensity.current.fontScale).sp
    BasicText(
        text = text,
        modifier = Modifier.weight(weight, fill = false),
        style = style.copy(textAlign = TextAlign.Center, lineHeight = LINE_HEIGHT, letterSpacing = style.relativeLetterSpacing()),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        autoSize = FitToBoundsTextAutoSize(
            minFontSize = scaledMinFontSize,
            maxFontSize = style.fontSize.takeOrElse { minFontSize },
            stepSize = FONT_SIZE_STEP,
        ),
    )
}

// The theme's sp letter spacing would not shrink with the auto-sized font (and grows with the font scale).
private fun TextStyle.relativeLetterSpacing(): TextUnit =
    if (letterSpacing.isSp && fontSize.isSp) (letterSpacing.value / fontSize.value).em else letterSpacing

@Composable
private fun GradeShareCenterLabelPreview(
    darkTheme: Boolean,
    selectedId: String?,
    holeDiameter: Dp = 100.dp,
) = AppTheme(darkTheme = darkTheme) {
    Surface {
        GradeShareCenterLabel(
            breakdown = GradeSharePreviewData.oralExam,
            selection = GradeShareSelection.resolve(GradeSharePreviewData.oralExam, selectedId),
            holeDiameter = holeDiameter,
        )
    }
}

@Preview(name = "Centre Default Light")
@Composable
private fun GradeShareCenterLabelDefaultPreview() = GradeShareCenterLabelPreview(darkTheme = false, selectedId = null)

@Preview(name = "Centre Selected Dark")
@Composable
private fun GradeShareCenterLabelSelectedPreview() = GradeShareCenterLabelPreview(darkTheme = true, selectedId = "structure")

@Preview(name = "Centre Default Inline 160 dp")
@Composable
private fun GradeShareCenterLabelInlinePreview() =
    GradeShareCenterLabelPreview(darkTheme = false, selectedId = null, holeDiameter = 80.dp)

@Preview(name = "Centre Default Font 1.3x", fontScale = 1.3f)
@Composable
private fun GradeShareCenterLabelFontScale13Preview() = GradeShareCenterLabelPreview(darkTheme = false, selectedId = null)

@Preview(name = "Centre Selected Font 2.0x", fontScale = 2.0f)
@Composable
private fun GradeShareCenterLabelFontScale20Preview() = GradeShareCenterLabelPreview(darkTheme = false, selectedId = "structure")
