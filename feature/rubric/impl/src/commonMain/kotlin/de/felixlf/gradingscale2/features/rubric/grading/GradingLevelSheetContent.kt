package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_auto_advance
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_clear
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_quick_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_share
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLeafItem
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLevelSheet
import de.felixlf.gradingscale2.entities.features.rubric.grading.quickPercentCommand
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.QuickPercentButtons
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

/**
 * Body of the level sheet (board lines 105–144): leaf name and share, "100%" and "0%", one row per level, the exact
 * percentage, the remembered "Go to the next criterion after choosing" checkbox and, for a leaf with a stored grade
 * (also a damaged one or one whose level is gone), "Clear grade". Scrolls, so Clear grade and the field stay reachable
 * with six levels, a large font or the keyboard open.
 */
@Composable
internal fun GradingLevelSheetContent(
    levelSheet: GradingLevelSheet,
    autoAdvance: Boolean,
    onCommand: (GradeStudentCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val leaf = levelSheet.leaf
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        GradingSheetHeader(
            title = nameOrMissing(leaf.name),
            meta = stringResource(Res.string.rubric_grading_share, leaf.shareText.localizedDecimals()),
            onClose = { onCommand(GradeStudentCommand.CloseSheet) },
        )
        LeafQuickPercentButtons(leaf, onCommand)
        leaf.options.forEach { option ->
            GradingLevelOptionRow(
                option = option,
                isPreview = option.levelKey == levelSheet.dashedLevelKey,
                onClick = { onCommand(GradeStudentCommand.ChooseLevel(leaf.criterionId, option.levelKey)) },
            )
        }
        ExactPercentSection(levelSheet = levelSheet, onCommand = onCommand)
        SheetFooter(levelSheet, autoAdvance, onCommand)
    }
}

/** Above the levels, so that they are in view when the sheet opens, however many levels there are. */
@Composable
private fun LeafQuickPercentButtons(leaf: GradingLeafItem, onCommand: (GradeStudentCommand) -> Unit) {
    val criterionName = nameOrMissing(leaf.name)
    QuickPercentButtons(
        selected = leaf.quickPercent,
        contentDescription = { percentText -> stringResource(Res.string.rubric_grading_quick_cd, criterionName, percentText) },
        onClick = { tapped -> onCommand(quickPercentCommand(leaf.criterionId, leaf.quickPercent, tapped)) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SheetFooter(levelSheet: GradingLevelSheet, autoAdvance: Boolean, onCommand: (GradeStudentCommand) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .toggleable(value = autoAdvance, role = Role.Checkbox) { onCommand(GradeStudentCommand.SetAutoAdvance(it)) },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = autoAdvance,
                onCheckedChange = null,
                modifier = Modifier.size(20.dp),
                colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
            )
            Text(
                text = stringResource(Res.string.rubric_grading_auto_advance),
                style = MaterialTheme.typography.bodyMedium.merge(TextStyle(fontSize = 14.sp, lineHeight = 20.sp)),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (levelSheet.canClear) {
            TextButton(
                onClick = { onCommand(GradeStudentCommand.ClearGrade(levelSheet.leaf.criterionId)) },
                modifier = Modifier.heightIn(min = 40.dp),
            ) {
                Text(
                    text = stringResource(Res.string.rubric_grading_clear),
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun GradingLevelSheetPreview(darkTheme: Boolean, uiState: GradeStudentUIState, autoAdvance: Boolean = true) =
    AppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            uiState.levelSheet?.let { GradingLevelSheetContent(levelSheet = it, autoAdvance = autoAdvance, onCommand = {}) }
        }
    }

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun GradingLevelSheetConjugationPreview() =
    GradingLevelSheetPreview(darkTheme = false, uiState = GradingPreviewData.levelSheet("conj"))

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun GradingLevelSheetConjugationDarkPreview() =
    GradingLevelSheetPreview(darkTheme = true, uiState = GradingPreviewData.levelSheet("conj"))

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun GradingLevelSheetFallbackPreview() =
    GradingLevelSheetPreview(darkTheme = false, uiState = GradingPreviewData.levelSheet("structure"))

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun GradingLevelSheetExactPreview() =
    GradingLevelSheetPreview(darkTheme = false, uiState = GradingPreviewData.levelSheet("accents", "88"), autoAdvance = false)

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun GradingLevelSheetFullPreview() =
    GradingLevelSheetPreview(darkTheme = false, uiState = GradingPreviewData.quickPercentSheet(QuickPercent.Full))

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun GradingLevelSheetZeroDarkPreview() =
    GradingLevelSheetPreview(darkTheme = true, uiState = GradingPreviewData.quickPercentSheet(QuickPercent.Zero))

@Preview(widthDp = 320, heightDp = 760, fontScale = 2f)
@Composable
private fun GradingLevelSheetFullHugeFontPreview() =
    GradingLevelSheetPreview(darkTheme = false, uiState = GradingPreviewData.quickPercentSheet(QuickPercent.Full))

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun GradingLevelSheetPercentPreview() =
    GradingLevelSheetPreview(darkTheme = false, uiState = GradingPreviewData.levelSheet("conj", "72,5"))

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun GradingLevelSheetInvalidPreview() =
    GradingLevelSheetPreview(darkTheme = true, uiState = GradingPreviewData.levelSheet("conj", "101"))

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun GradingLevelSheetCustomLevelsPreview() = GradingLevelSheetPreview(darkTheme = false, uiState = GradingPreviewData.customLevels)

@Preview(widthDp = 360, heightDp = 760, fontScale = 1.3f)
@Composable
private fun GradingLevelSheetLargeFontPreview() =
    GradingLevelSheetPreview(darkTheme = false, uiState = GradingPreviewData.levelSheet("accents", "88"))

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun GradingLevelSheetLevelGonePreview() =
    GradingLevelSheetPreview(darkTheme = false, uiState = GradingPreviewData.levelGoneSheet())

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun GradingLevelSheetDamagedPreview() =
    GradingLevelSheetPreview(darkTheme = false, uiState = GradingPreviewData.damagedLevelSheet())

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun GradingLevelSheetDamagedDarkPreview() =
    GradingLevelSheetPreview(darkTheme = true, uiState = GradingPreviewData.damagedLevelSheet())
