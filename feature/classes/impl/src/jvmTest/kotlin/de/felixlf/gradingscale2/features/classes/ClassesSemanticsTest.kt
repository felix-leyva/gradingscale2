package de.felixlf.gradingscale2.features.classes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.entities.features.classes.detail.SuggestionItem
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.detail.ClassActionsSheetContent
import de.felixlf.gradingscale2.features.classes.detail.ClassDesktopContent
import de.felixlf.gradingscale2.features.classes.detail.ClassDesktopHeader
import de.felixlf.gradingscale2.features.classes.detail.ClassPhoneContent
import de.felixlf.gradingscale2.features.classes.detail.ClassRouteDesktopContent
import de.felixlf.gradingscale2.features.classes.detail.EvaluationRow
import de.felixlf.gradingscale2.features.classes.detail.MembersTable
import de.felixlf.gradingscale2.features.classes.detail.NewStudentRow
import de.felixlf.gradingscale2.features.classes.detail.SuggestionRow
import de.felixlf.gradingscale2.features.classes.detail.studentsCardItems
import de.felixlf.gradingscale2.features.classes.list.AllStudentsCard
import de.felixlf.gradingscale2.features.classes.list.ClassCard
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a screen reader hears on the class screens: roles, disabled states and descriptions. */
@OptIn(ExperimentalTestApi::class)
class ClassesSemanticsTest {
    private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private fun ComposeUiTest.show(content: @Composable () -> Unit) {
        setContent { AppTheme { Box(modifier = Modifier.size(360.dp, 780.dp)) { content() } } }
        waitForIdle()
    }

    private fun ComposeUiTest.showPhone(uiState: ClassUIState) = show {
        ClassPhoneContent(uiState = uiState, onCommand = {}, onBack = {}, onMoreActions = {}, onOpenStudent = {}, onOpenEvaluation = {})
    }

    @Test
    fun rows_haveButtonRole() = runComposeUiTest {
        val evaluation = ClassesPreviewData.classNineB.evaluations.first()
        show {
            Column {
                ClassCard(item = ClassesPreviewData.classes.activeClasses.first(), onClick = {})
                AllStudentsCard(studentCount = 14, activeClassCount = 3, onClick = {})
                EvaluationRow(item = evaluation, onOpen = {})
                SuggestionRow(item = SuggestionItem("sofia", "Sofia Wolf", "SW", "9a"), onAdd = {})
                NewStudentRow(query = "So", className = "9b", isBlocked = false, onAddNew = {})
            }
        }
        val texts = listOf(
            ClassesPreviewData.classes.activeClasses.first().name,
            "All students",
            evaluation.name,
            "Sofia Wolf",
            "Add “So” as a new student",
        )
        texts.forEach { onNodeWithText(it).assertHasClickAction().assert(isButton) }
    }

    /** On both layouts: the row says what a tap does, and × stays its own button beside it. */
    @Test
    fun memberRow_opensTheStudent_andRemoveIsItsOwnButton() {
        val member = ClassesPreviewData.classNineB.members[1]
        val taps = mutableListOf<String>()
        val onCommand: (ClassCommand) -> Unit = { taps += "$it" }
        val phone: @Composable () -> Unit = {
            LazyColumn { studentsCardItems(ClassesPreviewData.classNineB, onCommand, onOpenStudent = { taps += it }) }
        }
        val desktop: @Composable () -> Unit = {
            MembersTable(ClassesPreviewData.classNineB, onCommand, onOpenStudent = { taps += it })
        }
        listOf(phone, desktop).forEach { content ->
            taps.clear()
            runComposeUiTest {
                show(content)
                onNodeWithText(member.name).assert(isButton).assert(opensStudent).performClick()
                onNodeWithContentDescription("Remove ${member.name} from 9b").assert(isButton).performClick()
            }
            assertEquals(listOf(member.studentId, "${ClassCommand.RemoveMember(member.studentId)}"), taps)
        }
    }

    private val opensStudent = SemanticsMatcher("click label is Open student") {
        it.config.getOrNull(SemanticsActions.OnClick)?.label == "Open student"
    }

    @Test
    fun newStudentRow_blocked_isADisabledButton() = runComposeUiTest {
        show { NewStudentRow(query = "Jonas Weber", className = "9b", isBlocked = true, onAddNew = {}) }
        onNodeWithText("“Jonas Weber” is already in 9b").assertIsNotEnabled().assert(isButton)
    }

    @Test
    fun actionRows_haveButtonRole_andNoneDeletesAnUnusedClass() = runComposeUiTest {
        show {
            ClassActionsSheetContent(
                uiState = ClassesPreviewData.unusedClass,
                onExportGrades = {},
                onCopyToNewClass = {},
                onSetArchived = {},
            )
        }
        onNode(hasText("Archive class") and isButton).assertIsEnabled().assertHasClickAction()
        onAllNodesWithText("Delete", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun desktopHeader_unusedClass_offersArchiveButNoDelete() = runComposeUiTest {
        show { ClassDesktopHeader(uiState = ClassesPreviewData.unusedClass, onCommand = {}, onExportGrades = {}, onCopyToNewClass = {}) }
        onNodeWithText("Archive").assertIsEnabled()
        onAllNodesWithText("Delete", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    /** On both layouts: what cannot be exported yet says why. */
    @Test
    fun exportGrades_needsAnEvaluation_andSaysSo() {
        var taps = 0
        val archivedAndUsed = ClassesPreviewData.classNineB.copy(isArchived = true)
        listOf(
            ClassesPreviewData.classNineB to true,
            archivedAndUsed to true,
            ClassesPreviewData.unusedClass to false,
        ).forEach { (state, isUsed) ->
            val sheet: @Composable () -> Unit = {
                ClassActionsSheetContent(state, onExportGrades = { taps++ }, onCopyToNewClass = {}, onSetArchived = {})
            }
            val desktop: @Composable () -> Unit = {
                ClassDesktopContent(
                    state,
                    onCommand = {},
                    onExportGrades = { taps++ },
                    onCopyToNewClass = {},
                    onOpenStudent = {},
                    onOpenEvaluation = {},
                )
            }
            runComposeUiTest {
                show(sheet)
                onNode(hasText("Export grades") and isButton).assertExportState(isUsed)
                onNodeWithText("No evaluations yet").run { if (isUsed) assertDoesNotExist() else assertExists() }
            }
            runComposeUiTest {
                show(desktop)
                onNode(hasText("Export grades") and isButton).assertExportState(isUsed)
                    .run { if (!isUsed) assert(hasStateDescription("No evaluations yet")) }
            }
        }
        assertEquals(4, taps)
    }

    private fun SemanticsNodeInteraction.assertExportState(isEnabled: Boolean) =
        if (isEnabled) assertIsEnabled().performClick() else assertIsNotEnabled()

    @Test
    fun footer_whileLoading_isDisabled() = runComposeUiTest {
        showPhone(ClassUIState.Loading)
        onNodeWithText("Add students").assertIsNotEnabled()
        onAllNodesWithContentDescription("Name missing", substring = true).assertCountEquals(0)
    }

    @Test
    fun footer_loaded_isEnabledAndNamesTheClass() = runComposeUiTest {
        showPhone(ClassesPreviewData.classNineB)
        onNodeWithContentDescription("Add students to 9b").assertIsEnabled().assertHasClickAction()
    }

    @Test
    fun phoneBack_saysItsTarget() = runComposeUiTest {
        showPhone(ClassesPreviewData.classNineB)
        onNodeWithContentDescription("Back to classes").assertHasClickAction()
    }

    @Test
    fun desktopRouteBack_saysItsTarget() = runComposeUiTest {
        show {
            ClassRouteDesktopContent(
                uiState = ClassesPreviewData.classNineB,
                onBack = {},
                onCommand = {},
                onExportGrades = {},
                onCopyToNewClass = {},
                onOpenStudent = {},
                onOpenEvaluation = {},
            )
        }
        onNodeWithContentDescription("Back to classes").assertHasClickAction()
    }

    @Test
    fun title_saysNameAndEditingClass() = runComposeUiTest {
        showPhone(ClassesPreviewData.classNineB)

        onAllNodes(hasText("9b") and isHeading()).assertCountEquals(1)
        onNodeWithText("Editing class").assertExists()
        onNodeWithText("· Saved").assertExists()
    }

    @Test
    fun title_archivedAndMissingName() = runComposeUiTest {
        showPhone(ClassesPreviewData.blankName.copy(isArchived = true))

        onAllNodes(hasText("Name missing") and isHeading()).assertCountEquals(1)
        onNodeWithText("Editing class · archived").assertExists()
    }

    @Test
    fun title_whileLoading_hasNoNameAndNoStatus() = runComposeUiTest {
        showPhone(ClassUIState.Loading)

        onAllNodes(hasText("Editing class") and isHeading()).assertCountEquals(1)
        onNodeWithText("Name missing").assertDoesNotExist()
        onNodeWithText("· Saved").assertDoesNotExist()
    }

    @Test
    fun pane_hasTheTitleButNoArrow() = runComposeUiTest {
        show {
            ClassDesktopContent(
                uiState = ClassesPreviewData.classNineB,
                onCommand = {},
                onExportGrades = {},
                onCopyToNewClass = {},
                onOpenStudent = {},
                onOpenEvaluation = {},
            )
        }

        onAllNodes(hasText("9b") and isHeading()).assertCountEquals(1)
        onAllNodesWithContentDescription("Back", substring = true).assertCountEquals(0)
    }
}
