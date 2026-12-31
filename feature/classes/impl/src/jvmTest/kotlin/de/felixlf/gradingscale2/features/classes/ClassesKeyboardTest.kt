package de.felixlf.gradingscale2.features.classes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.addstudents.AddStudentsPreviewData
import de.felixlf.gradingscale2.features.classes.addstudents.AddStudentsWindow
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.features.classes.detail.ClassPhoneContent
import de.felixlf.gradingscale2.features.classes.detail.EditClassWindowContent
import de.felixlf.gradingscale2.features.classes.newclass.NewClassFormContent
import de.felixlf.gradingscale2.features.classes.newclass.NewClassMode
import de.felixlf.gradingscale2.features.classes.students.AllStudentsPhoneContent
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The pages and sheets of the classes on a phone on its side. */
@OptIn(ExperimentalTestApi::class)
class ClassesKeyboardTest {
    private val quickAdd = hasSetTextAction() and hasContentDescription("Add a student", substring = true)

    private fun assertSeesFields(
        content: @Composable () -> Unit,
        fields: List<SemanticsMatcher> = listOf(hasSetTextAction()),
        closed: ComposeUiTest.() -> Unit,
    ) = KeyboardTestPhone.sideways.forEach { phone ->
        fields.forEach { field ->
            phone.run(content) {
                with(phone) {
                    focusField(field)
                    slideKeyboardTo()
                    assertSeesField()
                    slideKeyboardTo(0)
                    closed()
                }
            }
        }
    }

    @Composable
    private fun ClassPage(uiState: ClassUIState) = ClassPhoneContent(
        uiState = uiState,
        onCommand = {},
        onBack = {},
        onMoreActions = {},
        onOpenStudent = {},
        onOpenEvaluation = {},
    )

    @Test
    fun `The class page shows its name and Add a student`() = assertSeesFields(
        content = { ClassPage(ClassesPreviewData.classNineB) },
        fields = listOf(hasSetTextAction() and hasText("9b"), quickAdd),
        closed = {
            onNodeWithText("Add students").assertIsDisplayed()
            onNodeWithText("Editing class", substring = true).assertIsDisplayed()
        },
    )

    @Test
    fun `Add a student stays in view with its first suggestion`() = KeyboardTestPhone.sideways.forEach { phone ->
        var uiState by mutableStateOf(ClassesPreviewData.classNineB)
        phone.run({ ClassPage(uiState) }) {
            with(phone) {
                focusField(quickAdd)
                slideKeyboardTo()
                onNode(quickAdd).performTextInput("So")
                uiState = ClassesPreviewData.quickAddSo
                settle()
                assertEquals(focusedField().size.height.toFloat(), focusedField().boundsInRoot.height, "$phone")
                val suggestion = onNodeWithText("Sofia Wolf").fetchSemanticsNode().boundsInRoot
                assertTrue(suggestion.height > 0, "The suggestion is hidden on $phone")
            }
        }
    }

    @Composable
    private fun AllStudents() = Box(Modifier.statusBarsPadding()) {
        AllStudentsPhoneContent(StudentsPreviewData.allStudents, onCommand = {}, onBack = {})
    }

    @Test
    fun `All students shows the search`() = assertSeesFields(
        content = { AllStudents() },
        closed = { onNodeWithText("All students").assertIsDisplayed() },
    )

    /** Compose alone would leave the upper border of the field outside. */
    @Test
    fun `All students shows the whole search although its list was scrolled a little`() = KeyboardTestPhone(640, 360, keyboard = 235).run {
        run({ AllStudents() }) {
            focusField(hasSetTextAction())
            onNode(hasScrollToIndexAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 30f) }
            settle()
            assertTrue(focusedField().boundsInRoot.height < focusedField().size.height, "The list was not scrolled")
            slideKeyboardTo()
            assertSeesField()
        }
    }

    @Test
    fun `A tap beside the field closes the keyboard on both pages`() = KeyboardTestPhone(640, 360, keyboard = 170).run {
        assertTapCloses(
            textBeside = "Class name",
            field = hasSetTextAction() and hasText("9b"),
        ) { ClassPage(ClassesPreviewData.classNineB) }
        assertTapCloses(textBeside = "All students", field = hasSetTextAction()) { AllStudents() }
    }

    private fun KeyboardTestPhone.assertTapCloses(textBeside: String, field: SemanticsMatcher, page: @Composable () -> Unit) = run(page) {
        focusField(field)
        slideKeyboardTo()
        tapCenterOf(onNodeWithText(textBeside).fetchSemanticsNode())
        assertEquals(0, focusedFields(), textBeside)
    }

    @Test
    fun `Edit class shows the name`() = assertSeesFields(
        content = {
            AdaptiveModal(AdaptiveLayout.Phone, onDismissRequest = {}) {
                EditClassWindowContent(
                    uiState = ClassesPreviewData.classNineB,
                    layout = AdaptiveLayout.Phone,
                    onCommand = {},
                    onOpenStudent = {},
                    onClose = {},
                )
            }
        },
        closed = {
            onNodeWithText("Edit class").assertIsDisplayed()
            onNodeWithText("Saved").assertIsDisplayed()
        },
    )

    @Test
    fun `New class shows the name`() = assertSeesFields(
        content = {
            AdaptiveModal(AdaptiveLayout.Phone, onDismissRequest = {}) {
                NewClassFormContent(
                    nameState = rememberTextFieldState("10b"),
                    mode = NewClassMode.StartEmpty,
                    sources = ClassesPreviewData.copySources,
                    selectedSourceId = "9b",
                    layout = AdaptiveLayout.Phone,
                    onModeChange = {},
                    onSourceChange = {},
                    onCreate = {},
                    onClose = {},
                )
            }
        },
        closed = {
            onNodeWithText("New class").assertIsDisplayed()
            onNodeWithText("Create class").assertIsDisplayed()
        },
    )

    @Test
    fun `Add students shows the names and the search`() =
        listOf(AddStudentsPreviewData.board54, AddStudentsPreviewData.board55).forEach { state ->
            assertSeesFields(
                content = { AddStudentsWindow(state, AdaptiveLayout.Phone, onCommand = {}) },
                closed = { onNodeWithText("Add students", substring = true).assertIsDisplayed() },
            )
        }
}
