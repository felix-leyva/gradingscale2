package de.felixlf.gradingscale2.features.classes.render

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_member_removed_grades
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.detail.ClassActionsSheetContent
import de.felixlf.gradingscale2.features.classes.detail.ClassPhoneContent
import de.felixlf.gradingscale2.features.classes.list.ClassesPhoneContent
import de.felixlf.gradingscale2.features.classes.newclass.NewClassFormContent
import de.felixlf.gradingscale2.features.classes.newclass.NewClassMode
import de.felixlf.gradingscale2.features.classes.students.AllStudentsPlaceholder
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

private fun board(name: String, frame: ClassesRenderFrame = ClassesRenderFrame.Screen, content: @Composable () -> Unit) =
    ClassesRenderScreen(name, frame, ClassesRenderVariant.phone, content)

/** A long class screen: the board matrix plus the tall windows. */
private fun longBoard(name: String, content: @Composable () -> Unit) =
    ClassesRenderScreen(name, ClassesRenderFrame.Screen, ClassesRenderVariant.phone + ClassesRenderVariant.phoneTall, content)

/** A long sheet: the board matrix plus one tall 320 dp × 200 % window, so the whole sheet is in the image. */
private fun longSheet(name: String, content: @Composable () -> Unit) =
    ClassesRenderScreen(name, ClassesRenderFrame.PhoneSheet, ClassesRenderVariant.phone + ClassesRenderVariant.Phone320HugeTall, content)

private fun state(name: String, frame: ClassesRenderFrame = ClassesRenderFrame.Screen, content: @Composable () -> Unit) =
    ClassesRenderScreen(name, frame, ClassesRenderVariant.phoneStates, content)

/** Phone boards 50, 51, 52/67, 53, 56, 57 in the full matrix (51/52/53/57 also tall), plus the extra states in the reduced one. */
internal fun classesPhoneRenderScreens(): List<ClassesRenderScreen> = listOf(
    board("50-phone-classes") { ClassesList(isArchivedExpanded = false) },
    longSheet("51-phone-new-class-sheet") { NewClassForm(NewClassMode.CopyStudents) },
    longBoard("52-67-phone-class-9b") { ClassPhone(ClassesPreviewData.classNineB) },
    longBoard("53-phone-class-quick-add") { ClassPhone(ClassesPreviewData.quickAddSo) },
    board("56-phone-class-removed-undo") {
        val message = stringResource(Res.string.classes_member_removed_grades, "Mia Koch", "9b")
        ClassPhone(ClassesPreviewData.miaRemoved) {
            ShowingSnackbarHost(AdaptiveLayout.Phone, message, stringResource(Res.string.rubric_criteria_undo))
        }
    },
    longSheet("57-phone-class-actions-sheet") { ClassActions(ClassesPreviewData.classNineB) },
    state("state-phone-classes-archived-expanded") { ClassesList(isArchivedExpanded = true) },
    state("state-phone-classes-empty") {
        ClassesPhoneContent(ClassesPreviewData.noClasses, false, {}, {}, {}, {})
    },
    state("state-phone-new-class-start-empty", ClassesRenderFrame.PhoneSheet) { NewClassForm(NewClassMode.StartEmpty) },
    ClassesRenderScreen(
        "state-phone-class-already-in",
        ClassesRenderFrame.Screen,
        ClassesRenderVariant.phoneStates + ClassesRenderVariant.phoneTall,
    ) {
        ClassPhone(ClassesPreviewData.quickAddAlreadyIn)
    },
    state("state-phone-class-blank-name") { ClassPhone(ClassesPreviewData.blankName) },
    state("state-phone-class-no-members") { ClassPhone(ClassesPreviewData.noMembers) },
    state("state-phone-class-missing") { ClassPhone(ClassesPreviewData.missing) },
    state("state-phone-actions-unused-archived", ClassesRenderFrame.PhoneSheet) {
        ClassActions(ClassesPreviewData.archived.copy(evaluations = ClassesPreviewData.unusedClass.evaluations))
    },
    state("state-phone-all-students-stub") { AllStudentsPlaceholder(onBack = {}) },
)

@Composable
private fun ClassesList(isArchivedExpanded: Boolean) = ClassesPhoneContent(
    uiState = ClassesPreviewData.classes,
    isArchivedExpanded = isArchivedExpanded,
    onOpenClass = {},
    onOpenAllStudents = {},
    onToggleArchived = {},
    onNewClass = {},
)

@Composable
private fun ClassPhone(uiState: ClassUIState, snackbarHost: @Composable () -> Unit = {}) = ClassPhoneContent(
    uiState = uiState,
    onCommand = {},
    onBack = {},
    onMoreActions = {},
    onOpenEvaluation = {},
    snackbarHost = snackbarHost,
)

@Composable
private fun ClassActions(uiState: ClassUIState) =
    ClassActionsSheetContent(uiState = uiState, onCopyToNewClass = {}, onSetArchived = {}, onDelete = {})

@Composable
internal fun NewClassForm(mode: NewClassMode, layout: AdaptiveLayout = AdaptiveLayout.Phone, isSourceMenuExpanded: Boolean = false) =
    NewClassFormContent(
        nameState = rememberTextFieldState(if (mode == NewClassMode.CopyStudents) "10b" else ""),
        mode = mode,
        sources = ClassesPreviewData.copySources,
        selectedSourceId = "9b",
        layout = layout,
        onModeChange = {},
        onSourceChange = {},
        onCreate = {},
        onClose = {},
        isSourceMenuExpanded = isSourceMenuExpanded,
    )
