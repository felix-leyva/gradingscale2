package de.felixlf.gradingscale2.features.classes.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_archived_card_meta
import de.felixlf.gradingscale2.core.ui.resources.classes_no_students_preview
import de.felixlf.gradingscale2.entities.features.classes.list.ClassCardItem
import de.felixlf.gradingscale2.features.classes.components.ChevronIcon
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.evaluationCountText
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.features.classes.components.studentCountText
import de.felixlf.gradingscale2.features.classes.components.studentsAndEvaluationsText
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

private val CardShape = RoundedCornerShape(12.dp)

/**
 * A class on the phone list (board 50): raised card with name, counts and the member names on one line. Archived
 * classes get a dashed outline and no names preview, so they read as put away.
 */
@Composable
internal fun ClassCard(item: ClassCardItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (item.isArchived) 64.dp else 76.dp)
            .cardFrame(item.isArchived)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(if (item.isArchived) PaddingValues(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp) else CardPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = nameOrMissing(item.name),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (item.isArchived) FontWeight.Normal else FontWeight.Medium,
                    fontStyle = if (item.isNameMissing) FontStyle.Italic else FontStyle.Normal,
                ),
                color = if (item.isNameMissing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(text = metaText(item), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!item.isArchived) {
                Text(
                    text = item.namesPreview.ifEmpty { stringResource(Res.string.classes_no_students_preview) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ChevronIcon()
    }
}

private val CardPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 12.dp)

@Composable
private fun metaText(item: ClassCardItem): String = if (item.isArchived) {
    stringResource(Res.string.classes_archived_card_meta, studentCountText(item.studentCount), evaluationCountText(item.evaluationCount))
} else {
    studentsAndEvaluationsText(item.studentCount, item.evaluationCount)
}

@Composable
private fun Modifier.cardFrame(isArchived: Boolean): Modifier = if (isArchived) {
    val outline = MaterialTheme.colorScheme.outline
    clip(CardShape).drawBehind {
        val strokeWidth = 1.dp.toPx()
        val dash = 4.dp.toPx()
        drawRoundRect(
            color = outline,
            topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
            size = Size(size.width - strokeWidth, size.height - strokeWidth),
            cornerRadius = CornerRadius(12.dp.toPx()),
            style = Stroke(width = strokeWidth, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
        )
    }
} else {
    clip(CardShape)
        .background(MaterialTheme.rubricColors.raisedCard)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CardShape)
}

@Composable
private fun ClassCardPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ClassesPreviewData.classesWithBlankName.activeClasses.forEach { ClassCard(item = it, onClick = {}) }
            ClassesPreviewData.classes.archivedClasses.forEach { ClassCard(item = it, onClick = {}) }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun ClassCardLightPreview() = ClassCardPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun ClassCardDarkPreview() = ClassCardPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ClassCardHugeFontPreview() = ClassCardPreview(darkTheme = false)
