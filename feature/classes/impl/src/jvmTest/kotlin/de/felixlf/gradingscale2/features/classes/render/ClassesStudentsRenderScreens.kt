package de.felixlf.gradingscale2.features.classes.render

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_student_deleted
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesSelection
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIState
import de.felixlf.gradingscale2.entities.features.classes.students.SelectedStudentState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.features.classes.list.ClassesDesktopContent
import de.felixlf.gradingscale2.features.classes.students.AllStudentsDesktopContent
import de.felixlf.gradingscale2.features.classes.students.AllStudentsPhoneContent
import de.felixlf.gradingscale2.features.classes.students.AllStudentsRouteDesktopContent
import de.felixlf.gradingscale2.features.classes.students.DeleteStudentConfirm
import de.felixlf.gradingscale2.features.classes.students.StudentDetailsContent
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

private val sheetVariants = ClassesRenderVariant.phone + ClassesRenderVariant.Phone320HugeTall + ClassesRenderVariant.Phone320HugeTallDark
private val sheetStateVariants =
    listOf(ClassesRenderVariant.Phone360, ClassesRenderVariant.Phone360Dark, ClassesRenderVariant.Phone320HugeTall)
private val listStateVariants = ClassesRenderVariant.phoneStates

/**
 * Part C (#46 commit 3): boards 58 (phone list, also tall), 59 (student sheet body, also tall at 320 dp × 200 %) and 65
 * (desktop pane, Lena open) in the full matrices, plus the extra states: delete confirmation graded / in no class (sheet
 * and 480 dp dialog), the Undo snackbar after an ungraded delete, a student in no class without evaluations, the add
 * picker open, a blank name in every class, search with and without a match, no students, the panel hint (nothing
 * open or the student no longer exists), loading details, a pushed route at desktop width (its own Back) and the dialog of
 * a student opened from a class (#403).
 */
internal fun classesStudentsRenderScreens(): List<ClassesRenderScreen> = listOf(
    ClassesRenderScreen("58-phone-all-students", ClassesRenderFrame.Screen, ClassesRenderVariant.phone + ClassesRenderVariant.phoneTall) {
        PhoneList(StudentsPreviewData.allStudents)
    },
    ClassesRenderScreen("59-phone-student-sheet", ClassesRenderFrame.PhoneSheet, sheetVariants) { Sheet(StudentsPreviewData.lena) },
    ClassesRenderScreen("65-desktop-all-students-lena", ClassesRenderFrame.Screen, ClassesRenderVariant.desktop) {
        DesktopTab(StudentsPreviewData.lenaOpen)
    },
    ClassesRenderScreen("state-phone-student-delete-confirm-graded", ClassesRenderFrame.PhoneSheet, sheetStateVariants) {
        Confirm(StudentsPreviewData.lenaConfirm, AdaptiveLayout.Phone)
    },
    ClassesRenderScreen("state-phone-student-delete-confirm-no-class", ClassesRenderFrame.PhoneSheet, sheetStateVariants) {
        Confirm(StudentsPreviewData.noClassConfirm, AdaptiveLayout.Phone)
    },
    ClassesRenderScreen("state-phone-all-students-deleted-undo", ClassesRenderFrame.Screen, listStateVariants) {
        val message = stringResource(Res.string.classes_student_deleted, "Lena Hoffmann")
        PhoneList(StudentsPreviewData.afterDelete) {
            ShowingSnackbarHost(AdaptiveLayout.Phone, message, stringResource(Res.string.rubric_criteria_undo))
        }
    },
    ClassesRenderScreen("state-phone-student-no-class-no-evaluations", ClassesRenderFrame.PhoneSheet, sheetStateVariants) {
        Sheet(StudentsPreviewData.ninaNoClass)
    },
    ClassesRenderScreen("state-phone-student-add-to-class-open", ClassesRenderFrame.PhoneSheet, sheetStateVariants) {
        Sheet(StudentsPreviewData.lena, isAddToExpanded = true)
    },
    ClassesRenderScreen("state-phone-student-blank-every-class", ClassesRenderFrame.PhoneSheet, sheetStateVariants) {
        Sheet(StudentsPreviewData.blankEveryClass, isAddToExpanded = true)
    },
    ClassesRenderScreen("state-phone-all-students-search-le", ClassesRenderFrame.Screen, listStateVariants) {
        PhoneList(StudentsPreviewData.searchLe)
    },
    ClassesRenderScreen("state-phone-all-students-no-match", ClassesRenderFrame.Screen, listStateVariants) {
        PhoneList(StudentsPreviewData.noMatch)
    },
    ClassesRenderScreen("state-phone-all-students-none", ClassesRenderFrame.Screen, listStateVariants) {
        PhoneList(StudentsPreviewData.noStudents)
    },
    ClassesRenderScreen(
        "state-desktop-student-delete-confirm-graded",
        ClassesRenderFrame.DesktopDialog(480),
        ClassesRenderVariant.desktopStates,
    ) {
        Confirm(StudentsPreviewData.lenaConfirm, AdaptiveLayout.Desktop)
    },
    ClassesRenderScreen(
        "state-desktop-student-delete-confirm-no-class",
        ClassesRenderFrame.DesktopDialog(480),
        ClassesRenderVariant.desktopStates,
    ) {
        Confirm(StudentsPreviewData.noClassConfirm, AdaptiveLayout.Desktop)
    },
    ClassesRenderScreen(
        "state-desktop-class-student-dialog",
        ClassesRenderFrame.DesktopDialog(480),
        ClassesRenderVariant.desktopStates + ClassesRenderVariant.desktopTight + ClassesRenderVariant.Desktop1280Large,
    ) {
        ClassStudentDialog(StudentsPreviewData.lena)
    },
    ClassesRenderScreen(
        "state-desktop-class-student-dialog-blank",
        ClassesRenderFrame.DesktopDialog(480),
        ClassesRenderVariant.desktopStates,
    ) {
        ClassStudentDialog(StudentsPreviewData.blankEveryClass)
    },
    ClassesRenderScreen("state-desktop-student-no-class", ClassesRenderFrame.Screen, ClassesRenderVariant.desktopStates) {
        DesktopTab(StudentsPreviewData.ninaOpen)
    },
    ClassesRenderScreen("state-desktop-student-add-to-class-open", ClassesRenderFrame.Screen, ClassesRenderVariant.desktopStates) {
        DesktopTab(StudentsPreviewData.lenaOpen, isAddToExpanded = true)
    },
    ClassesRenderScreen("state-desktop-all-students-hint-or-missing", ClassesRenderFrame.Screen, ClassesRenderVariant.desktopStates) {
        DesktopTab(StudentsPreviewData.allStudents)
    },
    ClassesRenderScreen("state-desktop-all-students-loading-student", ClassesRenderFrame.Screen, ClassesRenderVariant.desktopStates) {
        DesktopTab(StudentsPreviewData.loadingStudent)
    },
    ClassesRenderScreen("state-desktop-all-students-no-match", ClassesRenderFrame.Screen, ClassesRenderVariant.desktopStates) {
        DesktopTab(StudentsPreviewData.noMatch)
    },
    ClassesRenderScreen("state-desktop-all-students-route-back", ClassesRenderFrame.Screen, ClassesRenderVariant.desktopStates) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AllStudentsRouteDesktopContent(
                StudentsPreviewData.lenaOpen,
                isAddToExpanded = false,
                onToggleAddTo = {},
                onBack = {},
                onCommand = {},
            )
        }
    },
)

@Composable
private fun PhoneList(uiState: AllStudentsUIState, snackbarHost: @Composable () -> Unit = {}) =
    AllStudentsPhoneContent(uiState = uiState, onCommand = {}, onBack = {}, snackbarHost = snackbarHost)

@Composable
private fun Sheet(student: SelectedStudentState, isAddToExpanded: Boolean = false) = StudentDetailsContent(
    student = student,
    layout = AdaptiveLayout.Phone,
    isAddToExpanded = isAddToExpanded,
    onToggleAddTo = {},
    onCommand = {},
    onClose = {},
)

/** The student opened from a class on desktop (#403): the panel's content with ×, on the colour of a dialog. */
@Composable
private fun ClassStudentDialog(student: SelectedStudentState) = StudentDetailsContent(
    student = student,
    layout = AdaptiveLayout.Desktop,
    isAddToExpanded = false,
    onToggleAddTo = {},
    onCommand = {},
    onClose = {},
)

@Composable
private fun Confirm(student: SelectedStudentState, layout: AdaptiveLayout) =
    DeleteStudentConfirm(confirmation = student.deleteConfirmation!!, layout = layout, isDeleting = false, onConfirm = {}, onCancel = {})

/** The list of classes with All students selected and its stateless pane (board 65 layout, no Koin). */
@Composable
private fun DesktopTab(uiState: AllStudentsUIState, isAddToExpanded: Boolean = false) = ClassesDesktopContent(
    uiState = ClassesPreviewData.classes.copy(selection = ClassesSelection.AllStudents),
    isArchivedExpanded = false,
    onSelect = {},
    onToggleArchived = {},
    onNewClass = {},
) { AllStudentsDesktopContent(uiState = uiState, isAddToExpanded = isAddToExpanded, onToggleAddTo = {}, onCommand = {}) }
