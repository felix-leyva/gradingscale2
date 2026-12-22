package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_percent_sign
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_remove_cd
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.rubric.LevelBadge
import de.felixlf.gradingscale2.uicomponents.rubric.LevelBadgeStyle
import org.jetbrains.compose.resources.stringResource

private val RAMP_BADGE_SIZE = 28.dp
private val NOTE_INDENT = 36.dp

/**
 * One custom level: ramp badge, name, "starts at" (fixed "0" on the last row), %, delete, and its note line. Without a
 * name, delete is announced with the row number ("Remove level 3"), which tells two unnamed levels apart.
 */
@Composable
internal fun CustomLevelRowItem(
    row: CustomLevelRow,
    onCommand: (LevelsStepCommand) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CustomLevelRowLayout(
                badge = {
                    val style = LevelBadgeStyle.Ramp(row.rampIndex)
                    LevelBadge(
                        text = row.number.toString(),
                        style = style,
                        size = RAMP_BADGE_SIZE,
                        fontSize = levelsBadgeFontSize(style, row.number.toString()),
                    )
                },
                name = {
                    LevelNameField(
                        value = row.name,
                        onValueChange = { onCommand(LevelsStepCommand.Rename(row.id, it)) },
                        number = row.number,
                    )
                },
                trailing = { StartGroup(row = row, onCommand = onCommand) },
            )
            Text(
                text = customLevelNoteText(row),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = noteColor(row),
                modifier = Modifier.padding(start = NOTE_INDENT),
            )
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun StartGroup(row: CustomLevelRow, onCommand: (LevelsStepCommand) -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (row.isLast) {
            Box(
                modifier = Modifier.levelStartWidth().heightIn(min = 44.dp).padding(horizontal = 9.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        } else {
            LevelStartField(
                value = row.startInput,
                errorText = row.error?.let { levelErrorText(it) },
                number = row.number,
                onValueChange = { onCommand(LevelsStepCommand.SetStart(row.id, it)) },
                modifier = Modifier.levelStartWidth(),
            )
        }
        Text(
            text = stringResource(Res.string.rubric_levels_percent_sign),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics {},
        )
        IconButton(onClick = { onCommand(LevelsStepCommand.RemoveLevel(row.id)) }, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = stringResource(Res.string.rubric_levels_remove_cd, row.name.ifBlank { row.number.toString() }),
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun noteColor(row: CustomLevelRow) = when {
    row.hasError -> MaterialTheme.colorScheme.error
    row.splitsGrade -> MaterialTheme.rubricColors.warning
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun CustomLevelRowItemPreview(darkTheme: Boolean, rows: List<CustomLevelRow>) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Column { rows.forEach { CustomLevelRowItem(row = it) } }
    }
}

@Preview(widthDp = 320)
@Composable
private fun CustomLevelRowItemLightPreview() = CustomLevelRowItemPreview(
    darkTheme = false,
    rows = LevelsPreviewData.grundschuleSplit.customRows,
)

@Preview(widthDp = 320)
@Composable
private fun CustomLevelRowItemInvalidDarkPreview() = CustomLevelRowItemPreview(
    darkTheme = true,
    rows = LevelsPreviewData.grundschuleInvalid.customRows,
)

@Preview(widthDp = 320, fontScale = 1.3f)
@Composable
private fun CustomLevelRowItemFontScale13Preview() = CustomLevelRowItemPreview(
    darkTheme = false,
    rows = LevelsPreviewData.grundschuleExceeds.customRows,
)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun CustomLevelRowItemFontScale20Preview() = CustomLevelRowItemPreview(
    darkTheme = false,
    rows = LevelsPreviewData.grundschuleExceeds.customRows,
)
