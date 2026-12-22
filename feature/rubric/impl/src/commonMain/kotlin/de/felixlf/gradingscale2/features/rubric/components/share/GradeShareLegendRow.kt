package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.rubric.CriterionShare
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing

private val MAIN_START_PADDING = 12.dp
private val SUB_START_PADDING = 36.dp

/** Legend row: swatch, name, note and share of the final grade; selectable so screen readers announce it. */
@Composable
internal fun GradeShareLegendRow(
    share: CriterionShare,
    swatchColor: Color,
    isSelected: Boolean,
    isEmphasized: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val isMain = share is CriterionShare.Main
    val highlight = if (isSelected) MaterialTheme.rubricColors.warningContainer else Color.Transparent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(highlight)
            .selectable(selected = isSelected, role = Role.Button, onClick = onClick)
            .alpha(if (isEmphasized) 1f else GRADE_SHARE_FADED_ALPHA)
            .padding(start = if (isMain) MAIN_START_PADDING else SUB_START_PADDING, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.size(if (isMain) 14.dp else 10.dp).clip(CircleShape).background(swatchColor))
        LegendLabels(share = share, isMain = isMain, modifier = Modifier.weight(1f))
        Text(
            text = gradeSharePercentText(share.shareOfTotal),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun LegendLabels(
    share: CriterionShare,
    isMain: Boolean,
    modifier: Modifier = Modifier,
) = Column(modifier = modifier) {
    Text(
        text = nameOrMissing(share.name),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (isMain) FontWeight.SemiBold else FontWeight.Normal,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = gradeShareNoteText(GradeShareNote.from(share)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun GradeShareLegendRowPreview(
    darkTheme: Boolean,
    shareId: String,
    isSelected: Boolean = false,
    isEmphasized: Boolean = true,
) = AppTheme(darkTheme = darkTheme) {
    val share = requireNotNull(GradeSharePreviewData.oralExam.shareById(shareId))
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        GradeShareLegendRow(
            share = share,
            swatchColor = MaterialTheme.rubricColors.shareColor(share),
            isSelected = isSelected,
            isEmphasized = isEmphasized,
        )
    }
}

@Preview(name = "Legend Row Main Light", widthDp = 360)
@Composable
private fun GradeShareLegendRowMainPreview() = GradeShareLegendRowPreview(darkTheme = false, shareId = "vocab")

@Preview(name = "Legend Row Sub Selected Dark", widthDp = 360)
@Composable
private fun GradeShareLegendRowSubSelectedPreview() = GradeShareLegendRowPreview(darkTheme = true, shareId = "range", isSelected = true)

@Preview(name = "Legend Row Graded Directly Faded", widthDp = 360)
@Composable
private fun GradeShareLegendRowFadedPreview() =
    GradeShareLegendRowPreview(darkTheme = false, shareId = "execution", isEmphasized = false)

@Preview(name = "Legend Row 320 dp 200 %", widthDp = 320, fontScale = 2f)
@Composable
private fun GradeShareLegendRowHugeFontPreview() = GradeShareLegendRowPreview(darkTheme = false, shareId = "structure")
