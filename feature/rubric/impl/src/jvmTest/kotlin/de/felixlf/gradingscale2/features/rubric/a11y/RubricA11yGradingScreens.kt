package de.felixlf.gradingscale2.features.rubric.a11y

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.features.rubric.grading.GradeStudentPhoneContent
import de.felixlf.gradingscale2.features.rubric.grading.GradingCalculationSheetContent
import de.felixlf.gradingscale2.features.rubric.grading.GradingLevelSheetContent
import de.felixlf.gradingscale2.features.rubric.grading.GradingPreviewData
import de.felixlf.gradingscale2.features.rubric.grading.GradingStudentSheetContent
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradeStudentDesktopContent
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradingDesktopPreviewData
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradingStudentMenuContent
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData

/** Grade phone (cards, level sheet + fallback, student sheet, calculation sheet) and desktop (grid, 16 levels, menu). */
internal fun rubricA11yGradingScreens(): List<RubricA11yScreen> = listOf(
    RubricA11yScreen.phone("grade-phone-provisional") { GradePhone(GradingPreviewData.lena) },
    RubricA11yScreen.phone("grade-phone-final") { GradePhone(GradingPreviewData.anna) },
    RubricA11yScreen.phone("grade-phone-custom-levels") { GradePhone(GradingPreviewData.customLevels) },
    RubricA11yScreen.phone("grade-level-sheet", RubricA11yFrame.PhoneSheet) { LevelSheet(GradingPreviewData.levelSheet("conj")) },
    RubricA11yScreen.phone("grade-level-sheet-fallback", RubricA11yFrame.PhoneSheet) {
        LevelSheet(GradingPreviewData.levelSheet("structure"))
    },
    RubricA11yScreen.phone("grade-student-sheet", RubricA11yFrame.PhoneSheet) {
        GradingStudentSheetContent(uiState = GradingPreviewData.lena, onCommand = {})
    },
    RubricA11yScreen.phone("grade-student-sheet-leavers", RubricA11yFrame.PhoneSheet) {
        GradingStudentSheetContent(uiState = GradingPreviewData.withLeavers, onCommand = {})
    },
    RubricA11yScreen.phone("grade-student-sheet-leavers-class-unnamed", RubricA11yFrame.PhoneSheet) {
        GradingStudentSheetContent(uiState = GradingPreviewData.withLeavers.copy(className = ""), onCommand = {})
    },
    RubricA11yScreen.phone("grade-calculation-sheet", RubricA11yFrame.PhoneSheet) {
        GradingCalculationSheetContent(uiState = GradingPreviewData.lena, onCommand = {})
    },
    RubricA11yScreen.desktop("grade-desktop") { GradeDesktop(GradingDesktopPreviewData.lena) },
    RubricA11yScreen.desktop("grade-desktop-16-levels") { GradeDesktop(GradingDesktopPreviewData.annaKmk) },
    RubricA11yScreen.desktop("grade-desktop-long-names") { GradeDesktop(GradingDesktopPreviewData.longNames) },
    studentMenu("", GradingDesktopPreviewData.anna),
    studentMenu("-leavers", GradingPreviewData.withLeavers),
    studentMenu("-leavers-long-class-name", GradingPreviewData.withLeavers.copy(className = EvaluationPreviewData.LONG_CLASS_NAME)),
    studentMenu("-leavers-class-unnamed", GradingPreviewData.withLeavers.copy(className = "")),
)

private fun studentMenu(state: String, uiState: GradeStudentUIState): RubricA11yScreen =
    RubricA11yScreen.desktop("grade-desktop-student-menu$state") {
        // The box takes the frame's minimum size, which would otherwise stretch the menu over the whole window.
        Box(modifier = Modifier.padding(24.dp)) {
            GradingStudentMenuContent(uiState = uiState, onCommand = {}, modifier = Modifier.width(300.dp))
        }
    }

@Composable
private fun GradePhone(uiState: GradeStudentUIState) {
    GradeStudentPhoneContent(uiState = uiState, onCommand = {}, onBack = {}, snackbarHostState = remember { SnackbarHostState() })
}

@Composable
private fun GradeDesktop(uiState: GradeStudentUIState) {
    GradeStudentDesktopContent(
        uiState = uiState,
        onCommand = {},
        onBack = {},
        onExport = {},
        snackbarHostState = remember { SnackbarHostState() },
    )
}

@Composable
private fun LevelSheet(uiState: GradeStudentUIState) {
    uiState.levelSheet?.let { GradingLevelSheetContent(levelSheet = it, autoAdvance = true, onCommand = {}) }
}
