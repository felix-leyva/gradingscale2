package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_back_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_next
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_previous
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.features.rubric.grading.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/** The field hugs the name between these bounds, then wraps it (OQ-6 A: student names are never truncated). */
private val FIELD_MIN_WIDTH = 240.dp
private val FIELD_MAX_WIDTH = 360.dp
private val TITLE_MIN_WIDTH = 200.dp
private val TITLE_MAX_WIDTH = 480.dp
private const val TITLE_MAX_LINES = 2

/**
 * Sticky desktop header (board lines 21–74), wrapping like the board's flex-wrap: back, title and subtitle, the student
 * field with its dropdown, Previous / Next student (disabled with one student), the save status, then — pushed to the
 * end — the result chip, "Swap axes" and Export, shown disabled until export is designed (OQ-1).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GradingDesktopHeader(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val result = uiState.result?.takeIf { uiState.showsGrading }
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(Res.string.rubric_grading_back_cd),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            TitleBlock(uiState)
            if (uiState.canOpenStudentSheet) {
                GradingStudentField(
                    uiState = uiState,
                    onCommand = onCommand,
                    modifier = Modifier.widthIn(min = FIELD_MIN_WIDTH, max = FIELD_MAX_WIDTH).width(IntrinsicSize.Max),
                )
            }
            StudentStepButtons(uiState.canSwitchStudent, onCommand)
            if (result != null) GradingSaveStatusLabel(uiState.saveStatus)
            Spacer(modifier = Modifier.weight(1f))
            if (result != null) {
                GradingResultChip(result)
                GradingSwapAxesButton(onClick = { onCommand(GradeStudentCommand.SetAxesSwapped(!uiState.axesSwapped)) })
                GradingExportButton()
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun TitleBlock(uiState: GradeStudentUIState) {
    val showsEvaluation = !uiState.isLoading && !uiState.isMissing
    Column(modifier = Modifier.widthIn(min = TITLE_MIN_WIDTH, max = TITLE_MAX_WIDTH)) {
        if (showsEvaluation) {
            Text(
                text = nameOrMissing(uiState.evaluationName),
                style = desktopSerifStyle(24, 32),
                color = if (uiState.isEvaluationNameMissing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                maxLines = TITLE_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            desktopSubtitle(uiState).takeIf { it.isNotEmpty() }?.let {
                Text(text = it, style = desktopTextStyle(12, 16), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StudentStepButtons(enabled: Boolean, onCommand: (GradeStudentCommand) -> Unit) {
    StepButton(
        text = stringResource(Res.string.rubric_grading_desktop_previous),
        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
        iconFirst = true,
        enabled = enabled,
    ) { onCommand(GradeStudentCommand.PreviousStudent) }
    StepButton(
        text = stringResource(Res.string.rubric_grading_desktop_next),
        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        iconFirst = false,
        enabled = enabled,
    ) { onCommand(GradeStudentCommand.NextStudent) }
}

/** Amber pill (board `--c-tertiary-container`): the chevron points the way the student changes. */
@Composable
private fun StepButton(text: String, icon: ImageVector, iconFirst: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.rubricColors.warningContainer,
            contentColor = MaterialTheme.rubricColors.onWarningContainer,
        ),
        contentPadding = if (iconFirst) PaddingValues(start = 10.dp, end = 16.dp) else PaddingValues(start = 16.dp, end = 10.dp),
    ) {
        if (iconFirst) Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text = text, style = desktopTextStyle(14, 20, FontWeight.Medium), modifier = Modifier.padding(horizontal = 4.dp))
        if (!iconFirst) Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun GradingDesktopHeaderPreview(darkTheme: Boolean, uiState: GradeStudentUIState) = AppTheme(darkTheme = darkTheme) {
    GradingDesktopHeader(uiState = uiState, onCommand = {}, onBack = {})
}

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderFinalPreview() = GradingDesktopHeaderPreview(darkTheme = false, uiState = GradingDesktopPreviewData.anna)

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderFinalDarkPreview() = GradingDesktopHeaderPreview(darkTheme = true, uiState = GradingDesktopPreviewData.anna)

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderProvisionalPreview() = GradingDesktopHeaderPreview(
    darkTheme = false,
    uiState = GradingDesktopPreviewData.lena,
)

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderNothingGradedDarkPreview() =
    GradingDesktopHeaderPreview(darkTheme = true, uiState = GradingDesktopPreviewData.paul)

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderSavingPreview() = GradingDesktopHeaderPreview(
    darkTheme = false,
    uiState = GradingDesktopPreviewData.annaSaving,
)

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderNotSavedDarkPreview() =
    GradingDesktopHeaderPreview(darkTheme = true, uiState = GradingDesktopPreviewData.annaNotSaved)

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderSingleStudentPreview() =
    GradingDesktopHeaderPreview(darkTheme = false, uiState = GradingDesktopPreviewData.singleStudent)

@Preview(widthDp = 1000)
@Composable
private fun GradingDesktopHeaderLongNamesPreview() = GradingDesktopHeaderPreview(
    darkTheme = false,
    uiState = GradingDesktopPreviewData.longNames,
)

@Preview(widthDp = 1000)
@Composable
private fun GradingDesktopHeaderNarrowPreview() = GradingDesktopHeaderPreview(darkTheme = false, uiState = GradingDesktopPreviewData.anna)

@Preview(widthDp = 1440, fontScale = 1.3f)
@Composable
private fun GradingDesktopHeaderLargeFontPreview() = GradingDesktopHeaderPreview(
    darkTheme = false,
    uiState = GradingDesktopPreviewData.anna,
)
