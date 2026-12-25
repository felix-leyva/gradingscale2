package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_close
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_done
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_next_criterion
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_title
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom
import de.felixlf.gradingscale2.uicomponents.adaptive.currentKeyboardRoom
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

private val CARD_SHAPE = RoundedCornerShape(12.dp)
private val SHEET_BADGE_SIZE = 36.dp

/**
 * Stateless sheet body: path, title, one multi-line field per level, "Next criterion" and "Done". Fields are wrapped
 * in key(row.criterionId, column.levelKey) so "Next criterion" never shows the previous criterion's text. The ×
 * button closes like "Done". [focusLevelKey] is the field the host wants focused once (wizard "Fill in"). Header and
 * buttons give way to the fields while the keyboard leaves no [room].
 */
@Composable
internal fun DescriptorSheetContent(
    row: DescriptorLeafRow,
    columns: ImmutableList<DescriptorLevelColumn>,
    isGradeMode: Boolean,
    onTextChange: (levelKey: String, text: String) -> Unit = { _, _ -> },
    onNextCriterion: () -> Unit = {},
    onDone: () -> Unit = {},
    modifier: Modifier = Modifier,
    focusLevelKey: String? = null,
    onFocusRequested: () -> Unit = {},
    room: KeyboardRoom = currentKeyboardRoom(),
) {
    Column(modifier = modifier.fillMaxHeight()) {
        if (room != KeyboardRoom.FieldOnly) {
            SheetHeader(row = row, isGradeMode = isGradeMode, isShort = room == KeyboardRoom.Short, onClose = onDone)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LevelFieldsCard(
                row = row,
                columns = columns,
                onTextChange = onTextChange,
                focusLevelKey = focusLevelKey,
                onFocusRequested = onFocusRequested,
            )
            Text(
                text = descriptorSheetWrittenText(row),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        if (room == KeyboardRoom.Full) SheetFooter(onNextCriterion = onNextCriterion, onDone = onDone)
    }
}

@Composable
private fun SheetHeader(row: DescriptorLeafRow, isGradeMode: Boolean, isShort: Boolean, onClose: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, bottom = 8.dp),
        verticalAlignment = if (isShort) Alignment.CenterVertically else Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = row.path,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = if (isShort) 1 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
            if (!isShort) {
                Text(
                    text = stringResource(Res.string.rubric_descriptors_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = descriptorSheetMetaText(row, isGradeMode),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
            Icon(imageVector = Icons.Default.Close, contentDescription = stringResource(Res.string.rubric_descriptors_close))
        }
    }
}

@Composable
private fun LevelFieldsCard(
    row: DescriptorLeafRow,
    columns: ImmutableList<DescriptorLevelColumn>,
    onTextChange: (levelKey: String, text: String) -> Unit,
    focusLevelKey: String?,
    onFocusRequested: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CARD_SHAPE)
            .background(MaterialTheme.rubricColors.raisedCard)
            .border(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant, shape = CARD_SHAPE),
    ) {
        columns.forEachIndexed { index, column ->
            key(row.criterionId, column.levelKey) {
                LevelFieldRow(
                    column = column,
                    text = row.texts.getOrElse(index) { "" },
                    onTextChange = { text -> onTextChange(column.levelKey, text) },
                    focusRequested = column.levelKey == focusLevelKey,
                    onFocusRequested = onFocusRequested,
                )
            }
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun LevelFieldRow(
    column: DescriptorLevelColumn,
    text: String,
    onTextChange: (String) -> Unit,
    focusRequested: Boolean,
    onFocusRequested: () -> Unit,
) {
    val label = descriptorLevelLabelText(column)
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        DescriptorLevelBadge(column = column, size = SHEET_BADGE_SIZE, modifier = Modifier.padding(top = 6.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            DescriptorTextArea(
                value = text,
                onValueChange = onTextChange,
                placeholder = descriptorPlaceholderText(column),
                style = DescriptorTextAreaStyle.Sheet,
                contentDescription = label,
                focusRequested = focusRequested,
                onFocusRequested = onFocusRequested,
            )
        }
    }
}

private val FOOTER_BUTTON_MIN_WIDTH = 140.dp

@Composable
private fun SheetFooter(onNextCriterion: () -> Unit, onDone: () -> Unit) {
    val rubricColors = MaterialTheme.rubricColors
    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    // FlowRow: at 320 dp × 200 % "Next criterion" would break mid-word in half the width; the buttons stack instead.
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val buttonModifier = Modifier.weight(1f).widthIn(min = fontScaledSize(FOOTER_BUTTON_MIN_WIDTH)).heightIn(min = 48.dp)
        Button(
            onClick = onNextCriterion,
            colors = ButtonDefaults.buttonColors(
                containerColor = rubricColors.warningContainer,
                contentColor = rubricColors.onWarningContainer,
            ),
            modifier = buttonModifier,
        ) {
            Text(text = stringResource(Res.string.rubric_descriptors_next_criterion), style = MaterialTheme.typography.labelLarge)
        }
        Button(onClick = onDone, modifier = buttonModifier) {
            Text(text = stringResource(Res.string.rubric_descriptors_done), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun DescriptorSheetContentPreview(
    darkTheme: Boolean,
    model: DescriptorEditorModel,
    room: KeyboardRoom = KeyboardRoom.Full,
) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        DescriptorSheetContent(
            row = requireNotNull(model.leafById(DescriptorPreviewData.ACCENTS_ID)),
            columns = model.columns,
            isGradeMode = model.isGradeMode,
            room = room,
        )
    }
}

@Preview(widthDp = 592, heightDp = 154)
@Composable
private fun DescriptorSheetContentShortPreview() = DescriptorSheetContentPreview(
    darkTheme = false,
    model = DescriptorPreviewData.germanModel,
    room = KeyboardRoom.Short,
)

@Preview(widthDp = 640, heightDp = 89)
@Composable
private fun DescriptorSheetContentFieldOnlyDarkPreview() = DescriptorSheetContentPreview(
    darkTheme = true,
    model = DescriptorPreviewData.germanModel,
    room = KeyboardRoom.FieldOnly,
)

@Preview(widthDp = 390, heightDp = 804)
@Composable
private fun DescriptorSheetContentGermanLightPreview() = DescriptorSheetContentPreview(
    darkTheme = false,
    model = DescriptorPreviewData.germanModel,
)

@Preview(widthDp = 390, heightDp = 804)
@Composable
private fun DescriptorSheetContentGermanDarkPreview() = DescriptorSheetContentPreview(
    darkTheme = true,
    model = DescriptorPreviewData.germanModel,
)

@Preview(widthDp = 390, heightDp = 804)
@Composable
private fun DescriptorSheetContentCustomLightPreview() = DescriptorSheetContentPreview(
    darkTheme = false,
    model = DescriptorPreviewData.customModel,
)

@Preview(widthDp = 390, heightDp = 804)
@Composable
private fun DescriptorSheetContentCustomDarkPreview() = DescriptorSheetContentPreview(
    darkTheme = true,
    model = DescriptorPreviewData.customModel,
)
