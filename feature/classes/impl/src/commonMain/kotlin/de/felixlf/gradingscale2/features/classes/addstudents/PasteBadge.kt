package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_badge_existing
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_badge_new
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_badge_skipped
import de.felixlf.gradingscale2.entities.features.classes.addstudents.PasteRowStatus
import de.felixlf.gradingscale2.entities.features.classes.addstudents.StudentClassesLine
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/** New (teal) / Existing (amber) / Skipped (grey) pill; one word that never wraps, so it grows taller at large text. */
@Composable
internal fun PasteBadge(status: PasteRowStatus, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val container: Color = when (status) {
        is PasteRowStatus.New -> colors.primaryContainer
        is PasteRowStatus.Existing -> MaterialTheme.rubricColors.warningContainer
        PasteRowStatus.Skipped -> colors.surfaceContainerHighest
    }
    val content: Color = when (status) {
        is PasteRowStatus.New -> colors.onPrimaryContainer
        is PasteRowStatus.Existing -> MaterialTheme.rubricColors.onWarningContainer
        PasteRowStatus.Skipped -> colors.onSurfaceVariant
    }
    val label = when (status) {
        is PasteRowStatus.New -> stringResource(Res.string.classes_paste_badge_new)
        is PasteRowStatus.Existing -> stringResource(Res.string.classes_paste_badge_existing)
        PasteRowStatus.Skipped -> stringResource(Res.string.classes_paste_badge_skipped)
    }
    Box(
        modifier = modifier.heightIn(min = 28.dp).clip(CircleShape).background(container).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = content,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun PasteBadgePreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PasteBadge(PasteRowStatus.New(hasSameNameStudent = false))
            PasteBadge(PasteRowStatus.Existing("sofia", StudentClassesLine.None))
            PasteBadge(PasteRowStatus.Skipped)
        }
    }
}

@Preview(widthDp = 320)
@Composable
private fun PasteBadgeLightPreview() = PasteBadgePreview(darkTheme = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PasteBadgeHugeDarkPreview() = PasteBadgePreview(darkTheme = true)
