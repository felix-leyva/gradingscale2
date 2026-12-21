package de.felixlf.gradingscale2.features.classes.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsState
import de.felixlf.gradingscale2.features.classes.addstudents.AddStudentsDesktopDialog
import de.felixlf.gradingscale2.features.classes.addstudents.AddStudentsFooter
import de.felixlf.gradingscale2.features.classes.addstudents.AddStudentsPhoneSheet
import de.felixlf.gradingscale2.features.classes.addstudents.AddStudentsPreviewData
import de.felixlf.gradingscale2.features.classes.addstudents.CandidateRow
import de.felixlf.gradingscale2.features.classes.addstudents.ClassFilterChips
import de.felixlf.gradingscale2.features.classes.addstudents.PastePreviewRow

private val sheetVariants = ClassesRenderVariant.phone + ClassesRenderVariant.Phone320HugeTall + ClassesRenderVariant.Phone320HugeTallDark
private val sheetStateVariants = ClassesRenderVariant.phoneStates
private val tallStateVariants = ClassesRenderVariant.phoneStates + ClassesRenderVariant.Phone320HugeTall
private val componentVariants = listOf(ClassesRenderVariant.Phone320Huge, ClassesRenderVariant.Phone320HugeDark)
private val dialogFrame = ClassesRenderFrame.DesktopDialog(maxWidthDp = 860)
private val desktopVariants = ClassesRenderVariant.desktop + ClassesRenderVariant.desktopTight
private val manyClassesVariants =
    listOf(ClassesRenderVariant.Desktop1280, ClassesRenderVariant.Desktop840Short, ClassesRenderVariant.Desktop840Huge)
private val longPasteVariants = listOf(ClassesRenderVariant.Desktop1280, ClassesRenderVariant.Desktop840Short)

/**
 * Issue #47: boards 54/68 (paste) and 55 (other classes) as the phone sheet in the full matrix plus 320 dp × 200 % in
 * the tall window (the 780 dp frame caps the sheet at 756 dp); 62 and 63 as the 860 dp dialog in every desktop size,
 * a short 840 × 600 window and 840 dp at 200 % (the dialog body scrolls there); the extra states; and the risky
 * components alone at 320 dp × 200 %, light and dark.
 */
internal fun addStudentsRenderScreens(): List<ClassesRenderScreen> = listOf(
    ClassesRenderScreen(
        "54-phone-add-students-paste",
        ClassesRenderFrame.PhoneSheet,
        sheetVariants,
    ) { Sheet(AddStudentsPreviewData.board54) },
    ClassesRenderScreen(
        "55-phone-add-students-other",
        ClassesRenderFrame.PhoneSheet,
        sheetVariants,
    ) { Sheet(AddStudentsPreviewData.board55) },
    ClassesRenderScreen(
        "62-desktop-add-students-paste",
        dialogFrame,
        desktopVariants,
    ) { Dialog(AddStudentsPreviewData.board54) },
    ClassesRenderScreen(
        "63-desktop-add-students-other",
        dialogFrame,
        desktopVariants,
    ) { Dialog(AddStudentsPreviewData.board63) },
    ClassesRenderScreen("state-phone-add-empty-paste", ClassesRenderFrame.PhoneSheet, sheetStateVariants) {
        Sheet(AddStudentsPreviewData.emptyPaste)
    },
    ClassesRenderScreen("state-phone-add-overridden", ClassesRenderFrame.PhoneSheet, tallStateVariants) {
        Sheet(AddStudentsPreviewData.overridden)
    },
    ClassesRenderScreen(
        "state-phone-add-failed",
        ClassesRenderFrame.PhoneSheet,
        tallStateVariants,
    ) { Sheet(AddStudentsPreviewData.failed) },
    ClassesRenderScreen("state-phone-add-club-select-all", ClassesRenderFrame.PhoneSheet, sheetStateVariants) {
        Sheet(AddStudentsPreviewData.board63)
    },
    ClassesRenderScreen("state-phone-add-no-match", ClassesRenderFrame.PhoneSheet, sheetStateVariants) {
        Sheet(AddStudentsPreviewData.noMatch)
    },
    ClassesRenderScreen("state-phone-add-everyone-in", ClassesRenderFrame.PhoneSheet, sheetStateVariants) {
        Sheet(AddStudentsPreviewData.everyoneIn)
    },
    ClassesRenderScreen("state-phone-add-no-members", ClassesRenderFrame.PhoneSheet, sheetStateVariants) {
        Sheet(AddStudentsPreviewData.noMembers)
    },
    ClassesRenderScreen("state-desktop-add-empty-paste", dialogFrame, ClassesRenderVariant.desktopStates) {
        Dialog(AddStudentsPreviewData.emptyPaste)
    },
    ClassesRenderScreen("state-desktop-add-no-match", dialogFrame, ClassesRenderVariant.desktopStates) {
        Dialog(AddStudentsPreviewData.noMatch)
    },
    ClassesRenderScreen(
        "state-desktop-add-failed",
        dialogFrame,
        ClassesRenderVariant.desktopStates,
    ) { Dialog(AddStudentsPreviewData.failed) },
    ClassesRenderScreen("state-desktop-add-adding", dialogFrame, ClassesRenderVariant.desktopStates) {
        Dialog(AddStudentsPreviewData.addingOther)
    },
    ClassesRenderScreen("state-desktop-add-many-classes", dialogFrame, manyClassesVariants) {
        Dialog(AddStudentsPreviewData.manyClasses)
    },
    ClassesRenderScreen("state-desktop-add-long-paste", dialogFrame, longPasteVariants) {
        Dialog(AddStudentsPreviewData.longPaste)
    },
    ClassesRenderScreen("state-phone-add-adding", ClassesRenderFrame.PhoneSheet, sheetStateVariants) {
        Sheet(AddStudentsPreviewData.adding)
    },
    ClassesRenderScreen("component-paste-rows", ClassesRenderFrame.Screen, componentVariants) {
        Components { AddStudentsPreviewData.allRowStatuses.forEach { PastePreviewRow(it, "9b", isDesktop = false, onToggle = {}) } }
    },
    ClassesRenderScreen("component-candidate-rows", ClassesRenderFrame.Screen, componentVariants) {
        Components { AddStudentsPreviewData.allCandidates.forEach { CandidateRow(it, isDesktop = false, onToggle = {}) } }
    },
    ClassesRenderScreen("component-filter-chips", ClassesRenderFrame.Screen, componentVariants) {
        Components { ClassFilterChips(AddStudentsPreviewData.board63.otherClasses.filters, onFilter = {}) }
    },
    ClassesRenderScreen("component-failed-footer", ClassesRenderFrame.Screen, componentVariants) {
        Components { AddStudentsFooter(AddStudentsPreviewData.failed, isDesktop = false, onConfirm = {}, onCancel = {}) }
    },
)

@Composable
private fun Sheet(state: AddStudentsState) = AddStudentsPhoneSheet(state = state, onCommand = {})

@Composable
private fun Dialog(state: AddStudentsState) = AddStudentsDesktopDialog(state = state, onCommand = {})

@Composable
private fun Components(
    content: @Composable () -> Unit,
) = Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
}
