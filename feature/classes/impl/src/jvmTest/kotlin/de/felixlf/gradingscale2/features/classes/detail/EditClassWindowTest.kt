package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.feature.classes.api.EditClassWindowEntry
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.koinInject
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** "Edit class" over an evaluation, with the real module of the feature on in-memory tables. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class EditClassWindowTest {
    private val world = ClassesTestWorld()
    private val storedName get() = world.classes.value.first { it.id == CLASS_ID }.name
    private val storedMembers get() = world.classes.value.first { it.id == CLASS_ID }.studentIds

    private val evaluationScreen = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }
    private var isWindowOpen by mutableStateOf(true)
    private var showsClassPage by mutableStateOf(false)
    private var classId by mutableStateOf(CLASS_ID)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        evaluationScreen.viewModelStore.clear()
        world.close()
        Dispatchers.resetMain()
    }

    @Composable
    private fun Content() = KoinIsolatedContext(world.koin) {
        AppTheme {
            if (showsClassPage) {
                ClassScreen(classId = classId, onBack = {}, onOpenClass = {}, onOpenEvaluation = {}, exportWindow = { _, _ -> })
            }
            CompositionLocalProvider(LocalViewModelStoreOwner provides evaluationScreen) {
                if (isWindowOpen) koinInject<EditClassWindowEntry>()(classId) { isWindowOpen = false }
            }
        }
    }

    private fun runWindow(widthDp: Int, block: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = widthDp, height = 800) {
        setContent { Content() }
        waitForIdle()
        block()
    }

    /** The phone sheet and the dialog of a wide window. */
    private fun onBothLayouts(block: ComposeUiTest.() -> Unit) = listOf(PHONE, WIDE).forEach { widthDp ->
        world.reset()
        isWindowOpen = true
        evaluationScreen.viewModelStore.clear()
        runWindow(widthDp, block)
    }

    private fun ComposeUiTest.nameField() = onNode(hasSetTextAction() and hasText(storedName))

    @Test
    fun `It shows the name and the members and nothing else of the class page`() = onBothLayouts {
        onNode(hasText("Edit class") and isHeading()).assertIsDisplayed()
        nameField().assertIsDisplayed()
        listOf("Jonas Weber", "Mia Koch").forEach { onNodeWithText(it).assertIsDisplayed() }
        onNodeWithContentDescription("Add students to 9b").assertHasClickAction()
        listOf("Evaluations", "Spanish oral exam", "Copy to a new class", "Archive", "Delete", "Editing class", "Add a student")
            .forEach { onAllNodesWithText(it, substring = true).assertCountEquals(0) }
    }

    @Test
    fun `Add students replaces it and comes back to it`() = onBothLayouts {
        onNodeWithContentDescription("Add students to 9b").performClick()
        waitForIdle()

        onAllNodesWithText("Edit class").assertCountEquals(0)
        onAllNodes(isDialog()).assertCountEquals(1)
        onNodeWithText("Other classes").assertIsDisplayed()

        onNodeWithContentDescription("Close").performClick()
        waitForIdle()

        onNodeWithText("Edit class").assertIsDisplayed()
        onAllNodes(isDialog()).assertCountEquals(1)
        assertEquals(true, isWindowOpen)
        onNodeWithContentDescription("Close").performClick()
        waitForIdle()
        onAllNodes(isDialog()).assertCountEquals(0)
        assertEquals(false, isWindowOpen)
    }

    @Test
    fun `An added student is in the list when it comes back, with the message on top`() = runWindow(PHONE) {
        onNodeWithContentDescription("Add students to 9b").performClick()
        onNodeWithText("Other classes").performClick()
        onNodeWithText("Sofia Wolf").performClick()
        onNodeWithText("Add 1 student").performClick()
        waitForIdle()

        onNodeWithText("Edit class").assertIsDisplayed()
        onNodeWithText("Sofia Wolf").assertIsDisplayed()
        onNodeWithText("1 student added to 9b.").assertIsDisplayed()
    }

    @Test
    fun `The Undo of a removed student is in reach`() = onBothLayouts {
        onNodeWithContentDescription("Remove Mia Koch from 9b").performClick()
        waitForIdle()
        onNodeWithText("Mia Koch").assertDoesNotExist()
        assertEquals(listOf("jonas"), storedMembers)

        onNodeWithText("Undo").assertIsDisplayed().performClick()
        waitForIdle()

        assertEquals(listOf("jonas", "mia"), storedMembers)
        onNodeWithText("Mia Koch").assertIsDisplayed()
    }

    /** The window itself opened a student: its name field, its × and no second window. */
    private fun ComposeUiTest.assertOnlyStudentOpen(name: String) {
        onAllNodesWithText("Edit class").assertCountEquals(0)
        onAllNodes(isDialog()).assertCountEquals(1)
        onNode(hasSetTextAction() and hasText(name)).assertIsDisplayed()
    }

    private fun ComposeUiTest.assertOnlyEditClassOpen() {
        onNode(hasText("Edit class") and isHeading()).assertIsDisplayed()
        onAllNodes(isDialog()).assertCountEquals(1)
        onAllNodesWithText("Delete student").assertCountEquals(0)
        assertEquals(true, isWindowOpen)
    }

    @Test
    fun `A tapped student replaces it, and closing the renamed student comes back to it`() = onBothLayouts {
        onNodeWithText("Mia Koch").performClick()
        waitForIdle()
        assertOnlyStudentOpen("Mia Koch")

        onNode(hasSetTextAction() and hasText("Mia Koch")).performTextReplacement("Mia Kochmann")
        onNodeWithContentDescription("Close").performClick()
        waitForIdle()

        assertOnlyEditClassOpen()
        listOf("Jonas Weber", "Mia Kochmann").forEach { onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun `A deleted student leaves it with the Undo in reach`() = onBothLayouts {
        onNodeWithText("Mia Koch").performClick()
        onNodeWithText("Delete student").performScrollTo().performClick()
        waitForIdle()

        assertOnlyEditClassOpen()
        onNodeWithText("Mia Koch").assertDoesNotExist()
        onNodeWithText("Mia Koch deleted.").assertIsDisplayed()
        onNodeWithText("Undo").performClick()
        waitForIdle()

        onNodeWithText("Mia Koch").assertIsDisplayed()
        assertOnlyEditClassOpen()
    }

    /** A recreated activity forgets the open window, but not the ViewModels of the evaluation. */
    @Test
    fun `It starts with the class after it went away with an open student`() = onBothLayouts {
        onNodeWithText("Mia Koch").performClick()
        waitForIdle()
        assertOnlyStudentOpen("Mia Koch")

        runOnIdle { isWindowOpen = false }
        waitForIdle()
        runOnIdle { isWindowOpen = true }
        waitForIdle()

        assertOnlyEditClassOpen()
    }

    @Test
    fun `The list is where it was after a student`() = onBothLayouts {
        runOnIdle { world.addToClass(CLASS_ID, (10..40).map { Student("s$it", "Student $it") }) }
        waitForIdle()
        onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Student 30"))
        waitForIdle()
        val before = onNodeWithText("Student 30").fetchSemanticsNode().positionInRoot

        onNodeWithText("Student 30").performClick()
        waitForIdle()
        assertOnlyStudentOpen("Student 30")
        onNodeWithContentDescription("Close").performClick()
        waitForIdle()

        assertOnlyEditClassOpen()
        assertEquals(before, onNodeWithText("Student 30").assertIsDisplayed().fetchSemanticsNode().positionInRoot)
    }

    @Test
    fun `A name typed just before closing is saved`() = onBothLayouts {
        nameField().performTextReplacement("9c")
        onNodeWithContentDescription("Close").performClick()
        waitForIdle()

        assertEquals(false, isWindowOpen)
        assertEquals("9c", storedName)
    }

    /** The write is still running when the evaluation is left too, which clears the ViewModel. */
    @Test
    fun `A name is saved when the evaluation is closed right after the window`() = runWindow(PHONE) {
        val gate = CompletableDeferred<Unit>().also { world.renameClassGate = it }
        nameField().performTextReplacement("9")
        waitForIdle()
        onNode(hasSetTextAction() and hasText("9")).performTextReplacement("10b")
        onNodeWithContentDescription("Close").performClick()
        waitForIdle()
        runOnIdle { evaluationScreen.viewModelStore.clear() }
        assertEquals("9b", storedName)

        runOnIdle { gate.complete(Unit) }
        waitForIdle()

        assertEquals("10b", storedName)
    }

    @Test
    fun `The open class page shows the new name`() {
        showsClassPage = true
        onBothLayouts {
            onNode(hasSetTextAction() and hasText("9b") and hasAnyDialogAncestor()).performTextReplacement("9c")
            onNodeWithContentDescription("Close").performClick()
            waitForIdle()

            onNode(hasText("9c") and isHeading()).assertIsDisplayed()
            onNode(hasSetTextAction() and hasText("9c")).assertIsDisplayed()
            assertEquals("9c", storedName)
        }
    }

    @Test
    fun `A class that is gone says so and offers nothing`() {
        classId = "gone"
        onBothLayouts {
            onNodeWithText("This class no longer exists.").assertIsDisplayed()
            onAllNodesWithText("Add students").assertCountEquals(0)
            onAllNodes(hasSetTextAction()).assertCountEquals(0)
            onNodeWithContentDescription("Close").assertHasClickAction()
        }
    }

    private fun hasAnyDialogAncestor() = androidx.compose.ui.test.hasAnyAncestor(isDialog())

    private companion object {
        const val CLASS_ID = "9b"
        const val PHONE = 400
        const val WIDE = 1300
    }
}
