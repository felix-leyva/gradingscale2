package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_header_level
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_header_starts_at
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import org.jetbrains.compose.resources.stringResource

private val CARD_SHAPE = RoundedCornerShape(12.dp)

/** The start fields below grow with their sp text, so the header column grows with the font too and stays above them. */
private val STARTS_AT_COLUMN_WIDTH = 108.dp

/** Bounded card (one lazy item): column header, one row per level keyed by id, and the footer. */
@Composable
internal fun CustomLevelsCard(
    model: LevelsStepModel,
    onCommand: (LevelsStepCommand) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CARD_SHAPE)
            .background(MaterialTheme.rubricColors.raisedCard)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CARD_SHAPE),
    ) {
        if (model.hasCustomLevels) ColumnHeader()
        model.customRows.forEach { row -> key(row.id) { CustomLevelRowItem(row = row, onCommand = onCommand) } }
        LevelsFooter(
            status = model.status,
            levelCount = model.customRows.size,
            canAddLevel = model.canAddLevel,
            onAddLevel = { onCommand(LevelsStepCommand.AddLevel) },
        )
    }
}

@Composable
private fun ColumnHeader() {
    val style = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
        fontWeight = FontWeight.Medium,
    )
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(Res.string.rubric_levels_header_level),
            style = style,
            color = color,
            modifier = Modifier.weight(1f).padding(start = 36.dp),
        )
        Text(
            text = stringResource(Res.string.rubric_levels_header_starts_at),
            style = style,
            color = color,
            modifier = Modifier.width(fontScaledSize(STARTS_AT_COLUMN_WIDTH)),
        )
    }
}

@Composable
private fun CustomLevelsCardPreview(darkTheme: Boolean, model: LevelsStepModel) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        CustomLevelsCard(model = model, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 390)
@Composable
private fun CustomLevelsCardKmkLightPreview() = CustomLevelsCardPreview(darkTheme = false, model = LevelsPreviewData.kmkPreset)

@Preview(widthDp = 390)
@Composable
private fun CustomLevelsCardOneLevelDarkPreview() = CustomLevelsCardPreview(darkTheme = true, model = LevelsPreviewData.oneLevel)
