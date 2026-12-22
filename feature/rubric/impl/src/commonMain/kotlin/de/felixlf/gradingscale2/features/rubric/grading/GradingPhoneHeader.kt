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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_back_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_choose_student_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_next_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_previous_cd
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

private val TITLE_MIN_WIDTH = 180.dp

/**
 * Board header: back, a full-height tappable title (student name serif 22/28, "Spanish oral exam · 9b · 3 of 6",
 * chevron) that opens the student sheet, previous / next (wrapping, disabled with one student) and a bottom divider.
 * Without a known student the title is the evaluation name and nothing opens; while loading or missing it is empty.
 * The name is never truncated (spec §11): it wraps and the header grows; when back + title would be narrower than
 * [TITLE_MIN_WIDTH] (large font scales) previous / next move to a second line, right-aligned.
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
                HeaderIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(Res.string.rubric_grading_back_cd), true, onBack)
                HeaderTitle(uiState, onClick = { onCommand(GradeStudentCommand.OpenStudentSheet) }, modifier = Modifier.weight(1f))
            }
            StudentSwitchButtons(uiState, onCommand)
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun StudentSwitchButtons(uiState: GradeStudentUIState, onCommand: (GradeStudentCommand) -> Unit) {
    Row {
        HeaderIconButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = stringResource(Res.string.rubric_grading_previous_cd),
            enabled = uiState.canSwitchStudent,
            onClick = { onCommand(GradeStudentCommand.PreviousStudent) },
        )
        HeaderIconButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = stringResource(Res.string.rubric_grading_next_cd),
            enabled = uiState.canSwitchStudent,
            onClick = { onCommand(GradeStudentCommand.NextStudent) },
        )
    }
}

@Composable
private fun HeaderIconButton(icon: ImageVector, contentDescription: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(imageVector = icon, contentDescription = contentDescription)
    }
}

@Composable
private fun HeaderTitle(uiState: GradeStudentUIState, onClick: () -> Unit, modifier: Modifier) {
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
            if (title != null) {
                Text(
                    text = nameOrMissing(title),
                    style = MaterialTheme.typography.titleLarge.merge(
                        TextStyle(fontFamily = FontFamily.Serif, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal),
                    ),
                    color = if (title.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
            }
            if (uiState.studentName != null) {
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

@Preview(widthDp = 360, fontScale = 1.3f)
@Composable
private fun GradingPhoneHeaderLargeFontPreview() = GradingPhoneHeaderPreview(darkTheme = false, uiState = GradingPreviewData.lena)

@Preview(widthDp = 360, fontScale = 2f)
@Composable
private fun GradingPhoneHeaderHugeFontPreview() = GradingPhoneHeaderPreview(darkTheme = false, uiState = GradingPreviewData.lena)
