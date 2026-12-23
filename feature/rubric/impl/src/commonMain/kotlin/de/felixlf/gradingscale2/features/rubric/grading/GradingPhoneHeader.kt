package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_choose_student_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_next_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_previous_cd
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.features.rubric.components.gradingBackDescription
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.cappedFontScaleFactor
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

private val TITLE_MIN_WIDTH = 180.dp
private val NAME_SIZE = 22.sp
private val LONG_NAME_SIZE = 14.sp

/** 28 sp at the full size. */
private val NAME_LINE_HEIGHT = (28f / 22f).em
private const val NAME_MAX_LINES_AT_FULL_SIZE = 2
private const val COMPACT_NAME_MAX_FONT_SCALE = 1.3f
private const val COMPACT_NAME_MAX_LINES = 2

/**
 * Board header: back, a full-height tappable title (student name serif 22/28, "Grading · 9b · 3 of 6",
 * chevron) that opens the student sheet, previous / next (wrapping, disabled with one student) and a bottom divider.
 * Without a known student the title is the evaluation name and nothing opens; while loading or missing it is empty.
 * The name is never truncated here (spec §11; only [GradingCompactHeader] may cut it): it wraps and the header grows,
 * in smaller letters from the third line on ([LongNameTextAutoSize]).
 * When back + title would be narrower than [TITLE_MIN_WIDTH], previous / next move to a second line, right-aligned.
 */
@Composable
internal fun GradingPhoneHeader(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.End,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).widthIn(min = fontScaledSize(TITLE_MIN_WIDTH)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GradingHeaderIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = gradingBackDescription(uiState.evaluationName),
                    enabled = true,
                    onClick = onBack,
                )
                GradingHeaderTitle(
                    uiState = uiState,
                    onClick = { onCommand(GradeStudentCommand.OpenStudentSheet) },
                    isCompact = false,
                    modifier = Modifier.weight(1f),
                )
            }
            StudentSwitchButtons(uiState, onCommand)
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
internal fun StudentSwitchButtons(uiState: GradeStudentUIState, onCommand: (GradeStudentCommand) -> Unit) {
    Row {
        GradingHeaderIconButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = stringResource(Res.string.rubric_grading_previous_cd),
            enabled = uiState.canSwitchStudent,
            onClick = { onCommand(GradeStudentCommand.PreviousStudent) },
        )
        GradingHeaderIconButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = stringResource(Res.string.rubric_grading_next_cd),
            enabled = uiState.canSwitchStudent,
            onClick = { onCommand(GradeStudentCommand.NextStudent) },
        )
    }
}

@Composable
internal fun GradingHeaderIconButton(icon: ImageVector, contentDescription: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(imageVector = icon, contentDescription = contentDescription)
    }
}

/**
 * The student menu's button, shared by both headers. [isCompact] keeps only the name, on at most [COMPACT_NAME_MAX_LINES]
 * lines whose growth stops at [COMPACT_NAME_MAX_FONT_SCALE].
 */
@Composable
internal fun GradingHeaderTitle(uiState: GradeStudentUIState, onClick: () -> Unit, isCompact: Boolean, modifier: Modifier = Modifier) {
    val showsEvaluation = !uiState.isLoading && !uiState.isMissing
    val title = uiState.studentName ?: uiState.evaluationName.takeIf { showsEvaluation }
    val canOpen = uiState.canOpenStudentSheet
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                enabled = canOpen,
                role = Role.Button,
                onClickLabel = stringResource(Res.string.rubric_grading_choose_student_cd),
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (title != null) NameText(title, isCompact)
            if (!isCompact && uiState.studentName != null) {
                Text(
                    text = gradingSubtitle(uiState),
                    style = MaterialTheme.typography.bodySmall.merge(TextStyle(fontSize = 12.sp, lineHeight = 16.sp)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (canOpen) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun NameText(name: String, isCompact: Boolean) {
    val size = NAME_SIZE * if (isCompact) cappedFontScaleFactor(COMPACT_NAME_MAX_FONT_SCALE) else 1f
    Text(
        text = nameOrMissing(name),
        style = MaterialTheme.typography.titleLarge.merge(
            TextStyle(
                fontFamily = FontFamily.Serif,
                fontSize = size,
                lineHeight = NAME_LINE_HEIGHT,
                fontWeight = FontWeight.Normal,
            ),
        ),
        color = if (name.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        maxLines = if (isCompact) COMPACT_NAME_MAX_LINES else Int.MAX_VALUE,
        overflow = if (isCompact) TextOverflow.Ellipsis else TextOverflow.Clip,
        autoSize = if (isCompact) null else LongNameTextAutoSize(NAME_SIZE, LONG_NAME_SIZE, NAME_MAX_LINES_AT_FULL_SIZE),
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun GradingPhoneHeaderPreview(darkTheme: Boolean, uiState: GradeStudentUIState) = AppTheme(darkTheme = darkTheme) {
    GradingPhoneHeader(uiState = uiState, onCommand = {}, onBack = {})
}

@Preview(widthDp = 390)
@Composable
private fun GradingPhoneHeaderLightPreview() = GradingPhoneHeaderPreview(darkTheme = false, uiState = GradingPreviewData.lena)

@Preview(widthDp = 390)
@Composable
private fun GradingPhoneHeaderDarkPreview() = GradingPhoneHeaderPreview(darkTheme = true, uiState = GradingPreviewData.lena)

@Preview(widthDp = 360)
@Composable
private fun GradingPhoneHeaderLongNamePreview() = GradingPhoneHeaderPreview(
    darkTheme = false,
    uiState = GradingPreviewData.lena.copy(studentName = "Maximilian Alexander von Hohenstein-Liebenfels"),
)

@Preview(widthDp = 360)
@Composable
private fun GradingPhoneHeaderNameMissingSingleStudentPreview() = GradingPhoneHeaderPreview(
    darkTheme = true,
    uiState = GradingPreviewData.lena.copy(
        studentName = "",
        position = 1,
        students = GradingPreviewData.lena.students.take(1).toImmutableList(),
    ),
)

@Preview(widthDp = 320, fontScale = 1.15f)
@Composable
private fun GradingPhoneHeaderLargeFontPreview() = GradingPhoneHeaderPreview(darkTheme = false, uiState = GradingPreviewData.lena)
