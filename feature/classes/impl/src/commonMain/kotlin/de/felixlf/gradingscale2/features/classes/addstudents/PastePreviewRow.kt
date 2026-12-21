package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_different_person
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_same_person
import de.felixlf.gradingscale2.entities.features.classes.addstudents.PasteRowItem
import de.felixlf.gradingscale2.entities.features.classes.addstudents.PasteRowStatus
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.isLargeFontScale
import org.jetbrains.compose.resources.stringResource

/**
 * One previewed line (boards 54 / 62): name, note, the "Different person?" / "Same person" toggle and the badge. From
 * 150 % text the badge moves below the note, so the name keeps the row's width (no mid-word breaks at 320 dp × 200 %).
 * Name, note and badge are read as one item; the toggle stays its own button.
 */
@Composable
internal fun PastePreviewRow(
    item: PasteRowItem,
    className: String,
    isDesktop: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rowModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.rubricColors.raisedCard)
        .semantics(mergeDescendants = true) {}
        .padding(start = if (isDesktop) 16.dp else 12.dp, top = 6.dp, end = 8.dp, bottom = 6.dp)
    if (isLargeFontScale()) {
        Column(modifier = rowModifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            RowTexts(item, className, onToggle)
            PasteBadge(item.status)
        }
    } else {
        Row(modifier = rowModifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            RowTexts(item, className, onToggle, Modifier.weight(1f))
            PasteBadge(item.status)
        }
    }
}

@Composable
private fun RowTexts(item: PasteRowItem, className: String, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodyLarge,
            color = if (item.status == PasteRowStatus.Skipped) colors.onSurfaceVariant else colors.onSurface,
        )
        Text(text = pasteRowNote(item, className), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        toggleLabel(item.status)?.let { label ->
            TextButton(
                onClick = onToggle,
                modifier = Modifier.heightIn(min = 36.dp).offset(x = (-8).dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(text = label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium))
            }
        }
    }
}

/** Existing rows offer "Different person?"; a row marked as a different person offers "Same person" (spec §5.3.2). */
@Composable
private fun toggleLabel(status: PasteRowStatus): String? = when {
    status is PasteRowStatus.Existing -> stringResource(Res.string.classes_paste_different_person)
    status is PasteRowStatus.New && status.hasSameNameStudent -> stringResource(Res.string.classes_paste_same_person)
    else -> null
}

@Composable
private fun PastePreviewRowsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AddStudentsPreviewData.allRowStatuses.forEach { row -> PastePreviewRow(row, "9b", isDesktop = false, onToggle = {}) }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun PastePreviewRowLightPreview() = PastePreviewRowsPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun PastePreviewRowDarkPreview() = PastePreviewRowsPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PastePreviewRowHugePreview() = PastePreviewRowsPreview(darkTheme = false)
