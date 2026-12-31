package de.felixlf.gradingscale2.features.classes.render

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_member_removed_grades
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesSelection
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.features.classes.detail.ClassDesktopContent
import de.felixlf.gradingscale2.features.classes.detail.ClassRouteDesktopContent
import de.felixlf.gradingscale2.features.classes.list.ClassesDesktopContent
import de.felixlf.gradingscale2.features.classes.newclass.NewClassMode
import de.felixlf.gradingscale2.features.classes.students.AllStudentsDesktopContent
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.collections.immutable.toPersistentList
import org.jetbrains.compose.resources.stringResource

private fun board(name: String, frame: ClassesRenderFrame = ClassesRenderFrame.Screen, content: @Composable () -> Unit) =
    ClassesRenderScreen(name, frame, ClassesRenderVariant.desktop, content)

private fun state(name: String, frame: ClassesRenderFrame = ClassesRenderFrame.Screen, content: @Composable () -> Unit) =
    ClassesRenderScreen(name, frame, ClassesRenderVariant.desktopStates, content)

/** Desktop boards 61/69 and 64 in the full matrix, plus the extra states. The pane is the stateless body (no Koin). */
internal fun classesDesktopRenderScreens(): List<ClassesRenderScreen> = listOf(
    board("61-69-desktop-classes-class-9b") { Desktop(ClassesPreviewData.classes, ClassesPreviewData.classNineB) },
    board("64-desktop-new-class-dialog", ClassesRenderFrame.DesktopDialog(maxWidthDp = 560)) {
        NewClassForm(NewClassMode.CopyStudents, layout = AdaptiveLayout.Desktop)
    },
    state("state-desktop-class-unused-quick-add") {
        Desktop(ClassesPreviewData.classes, ClassesPreviewData.quickAddSo.copy(evaluations = ClassesPreviewData.unusedClass.evaluations))
    },
    state("state-desktop-removed-undo") {
        val message = stringResource(Res.string.classes_member_removed_grades, "Mia Koch", "9b")
        Desktop(listWithoutMia, ClassesPreviewData.miaRemoved) {
            ShowingSnackbarHost(AdaptiveLayout.Desktop, message, stringResource(Res.string.rubric_criteria_undo))
        }
    },
    state("state-desktop-archived-expanded-blank-name") {
        Desktop(
            ClassesPreviewData.classesWithBlankName.copy(selection = ClassesSelection.Class("8b")),
            ClassesPreviewData.archived,
            isArchivedExpanded = true,
        )
    },
    state("state-desktop-no-classes") { Desktop(ClassesPreviewData.noClasses.copy(selection = ClassesSelection.AllStudents), null) },
    state("state-desktop-class-route-back") { ClassRoute(ClassesPreviewData.classNineB) },
    state("state-desktop-class-route-missing") { ClassRoute(ClassesPreviewData.missing) },
    state("state-desktop-new-class-dropdown-open", ClassesRenderFrame.DesktopDialog(maxWidthDp = 560)) {
        NewClassForm(NewClassMode.CopyStudents, layout = AdaptiveLayout.Desktop, isSourceMenuExpanded = true)
    },
)

/** The list after Mia's removal, so the navigation's "5 students" agrees with the pane. */
private val listWithoutMia = ClassesPreviewData.classes.copy(
    activeClasses = ClassesPreviewData.classes.activeClasses.map { card ->
        if (card.classId == "9b") card.copy(studentCount = 5, namesPreview = card.namesPreview.replace("Mia Koch, ", "")) else card
    }.toPersistentList(),
)

@Composable
private fun Desktop(
    list: ClassesUIState,
    pane: ClassUIState?,
    isArchivedExpanded: Boolean = false,
    snackbarHost: @Composable () -> Unit = {},
) = ClassesDesktopContent(
    uiState = list,
    isArchivedExpanded = isArchivedExpanded,
    onSelect = {},
    onToggleArchived = {},
    onNewClass = {},
    snackbarHost = snackbarHost,
) {
    if (pane != null) {
        ClassDesktopContent(
            uiState = pane,
            onCommand = {},
            onExportGrades = {},
            onCopyToNewClass = {},
            onOpenStudent = {},
            onOpenEvaluation = {},
        )
    } else {
        val students = if (list.studentCount == 0) StudentsPreviewData.noStudents else StudentsPreviewData.allStudents
        AllStudentsDesktopContent(uiState = students, isAddToExpanded = false, onToggleAddTo = {}, onCommand = {})
    }
}

/** A ClassRoute pushed at phone width, then shown at desktop width: a screen above the list, so it has its own Back. */
@Composable
private fun ClassRoute(uiState: ClassUIState) = Surface(color = MaterialTheme.colorScheme.background) {
    ClassRouteDesktopContent(
        uiState = uiState,
        onBack = {},
        onCommand = {},
        onExportGrades = {},
        onCopyToNewClass = {},
        onOpenStudent = {},
        onOpenEvaluation = {},
    )
}
