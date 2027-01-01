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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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

private const val COMPACT_NAME_MAX_FONT_SCALE = 1.3f
private const val COMPACT_NAME_MAX_LINES = 2
private val longNameAutoSize = LongNameTextAutoSize(
    normalSize = GradingNameFit.Normal.fontSize,
    longNameSize = GradingNameFit.WideWord.fontSize,
    maxLinesAtNormalSize = 2,
)

/**
 * Board header: back, a full-height tappable title (student name serif 22/28, "Grading · 9b · 3 of 6",
 * chevron) that opens the student sheet, previous / next (wrapping, disabled with one student) and a bottom divider.
 * Without a known student the title is the evaluation name and nothing opens; while loading or missing it is empty.
 * The name is never truncated here (spec §11; only [GradingCompactHeader] may cut it): it wraps and the header grows,
 * in smaller letters when it would take too much height ([GradingNameFit]).
 * When back + title would be narrower than [TITLE_MIN_WIDTH] or than a word that is too wide in small letters too, previous /
 * next move to a second line, right-aligned. Not for a name that also needs a fourth line: a small phone has no height for
 * both, so previous / next stay beside it and a word that is too wide even in the smallest letters is split.
 */
@Composable
internal fun GradingPhoneHeader(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nameFit = uiState.studentName?.let { gradingNameFit(it) } ?: GradingNameFit.Normal
    val titleMinWidth = fontScaledSize(TITLE_MIN_WIDTH)
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .padding(horizontal = 4.dp, vertical = if (nameFit == GradingNameFit.VeryLong) 4.dp else 8.dp),
            horizontalArrangement = Arrangement.End,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                // A fixed width hides the words of the name from the FlowRow: in small letters they need no row of their own.
                modifier = Modifier.weight(1f)
                    .then(if (nameFit == GradingNameFit.Normal) Modifier.widthIn(min = titleMinWidth) else Modifier.width(titleMinWidth)),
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
                    nameFit = nameFit,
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
 * lines whose growth stops at [COMPACT_NAME_MAX_FONT_SCALE]. [nameFit] is for a name that is not compact.
 */
@Composable
internal fun GradingHeaderTitle(
    uiState: GradeStudentUIState,
    onClick: () -> Unit,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
    nameFit: GradingNameFit = GradingNameFit.Normal,
    onNameCut: (Boolean) -> Unit = {},
) {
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
            if (title != null) NameText(title, isCompact, nameFit, onNameCut)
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
private fun NameText(name: String, isCompact: Boolean, nameFit: GradingNameFit, onNameCut: (Boolean) -> Unit) {
    val size = nameFit.fontSize * if (isCompact) cappedFontScaleFactor(COMPACT_NAME_MAX_FONT_SCALE) else 1f
    Text(
        text = nameOrMissing(name),
        style = gradingNameStyle(size),
        color = if (name.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        maxLines = if (isCompact) COMPACT_NAME_MAX_LINES else Int.MAX_VALUE,
        overflow = if (isCompact) TextOverflow.Ellipsis else TextOverflow.Clip,
        autoSize = if (isCompact || nameFit != GradingNameFit.Normal) null else longNameAutoSize,
        // Not hasVisualOverflow: with an ellipsis it is also true for a whole name that is narrower than its space.
        onTextLayout = { onNameCut(it.multiParagraph.didExceedMaxLines) },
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
private fun GradingPhoneHeaderVeryLongNamePreview() = GradingPhoneHeaderPreview(
    darkTheme = false,
    uiState = GradingPreviewData.lena.copy(studentName = "Maximiliane Konstantinopoulos-Schwarzenberger Von Und Zu Hohenlohe"),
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
