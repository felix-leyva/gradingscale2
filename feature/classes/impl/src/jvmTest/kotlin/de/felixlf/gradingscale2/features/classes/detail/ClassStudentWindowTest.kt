package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import de.felixlf.gradingscale2.features.classes.list.ClassesScreen
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val SAVE_FAILED = "Couldn't save the change. Try again."
private const val PANEL_HINT = "Choose a student to see their classes and grades."

/** A student opened from a class (#403), on every screen that shows a class: phone, wide route and the pane of the list. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ClassStudentWindowTest {
    private val world = ClassesTestWorld()
    private val screen = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    /** Back of the phone, and Escape of the desktop: its window turns an Escape that no text field takes into Back. */
    private val backInput = DirectNavigationEventInput()
    private var leftScreenCount = 0
    private val window = object : NavigationEventDispatcherOwner {
        override val navigationEventDispatcher = NavigationEventDispatcher { leftScreenCount++ }.apply { addInput(backInput) }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        screen.viewModelStore.clear()
        world.close()
        Dispatchers.resetMain()
    }

    private val classRoute: @Composable () -> Unit = {
        ClassScreen(classId = "9b", onBack = {}, onOpenClass = {}, onOpenEvaluation = {}, exportWindow = { _, _ -> })
    }

    /** 9b is the first active class, so the list opens with it. */
    private val classesList: @Composable () -> Unit = {
        ClassesScreen(onOpenClass = {}, onOpenAllStudents = {}, onOpenEvaluation = {}, exportWindow = { _, _ -> })
    }

    private fun run(widthDp: Int, content: @Composable () -> Unit, block: ComposeUiTest.() -> Unit) {
        world.reset()
        screen.viewModelStore.clear()
        runDesktopComposeUiTest(width = widthDp, height = 800) {
            setContent {
                KoinIsolatedContext(world.koin) {
                    AppTheme {
                        CompositionLocalProvider(
                            LocalViewModelStoreOwner provides screen,
                            LocalNavigationEventDispatcherOwner provides window,
                            content = content,
                        )
                    }
                }
            }
            waitForIdle()
            block()
        }
    }

    private fun onEveryHost(block: ComposeUiTest.() -> Unit) {
        run(PHONE, classRoute, block)
        onWideHosts(block)
    }

    private fun onWideHosts(block: ComposeUiTest.() -> Unit) {
        run(WIDE, classRoute, block)
        run(WIDE, classesList, block)
    }

    private val inDialog = hasAnyAncestor(isDialog())

    private fun ComposeUiTest.row(name: String) = onNode(hasText(name) and hasClickAction() and !hasSetTextAction() and !inDialog)

    private fun ComposeUiTest.nameField(name: String) = onNode(hasSetTextAction() and hasText(name) and inDialog)

    private fun ComposeUiTest.open(name: String) {
        row(name).performClick()
        waitForIdle()
        onAllNodes(isDialog()).assertCountEquals(1)
        nameField(name).assertIsDisplayed()
    }

    private fun ComposeUiTest.close() {
        onNodeWithContentDescription("Close").performClick()
        assertClosed()
    }

    private fun ComposeUiTest.pressBack() {
        runOnIdle { backInput.backCompleted() }
        waitForIdle()
    }

    private fun ComposeUiTest.assertClosed() {
        waitForIdle()
        onAllNodes(isDialog()).assertCountEquals(0)
    }

    private fun ComposeUiTest.tapDeleteStudent() {
        onNodeWithText("Delete student").performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.assertSaidOnce(text: String) {
        onAllNodesWithText(text).assertCountEquals(1)
        onNodeWithText(text).assertIsDisplayed()
    }

    @Test
    fun `A tap opens the tapped student and a new name is in the class at once`() = onEveryHost {
        open("Mia Koch")
        nameField("Mia Koch").performTextReplacement("Mia Kochmann")
        waitForIdle()

        row("Mia Kochmann").assertExists()
        row("Jonas Weber").assertExists()
        close()
        row("Mia Kochmann").assertIsDisplayed()
    }

    @Test
    fun `Enter opens the student, Escape closes only them and the row has the focus again`() = onWideHosts {
        row("Mia Koch").requestFocus()
        row("Mia Koch").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        nameField("Mia Koch").assertIsDisplayed()

        pressBack()

        assertClosed()
        assertEquals(0, leftScreenCount)
        row("Mia Koch").assertIsFocused()
    }

    @Test
    fun `The next student shows nothing of the one before`() = onEveryHost {
        world.gradedStudentIds = setOf("mia")
        open("Mia Koch")
        nameField("Mia Koch").performTextReplacement("Mia Kochmann")
        tapDeleteStudent()
        onNodeWithText("Delete Mia Kochmann?").assertIsDisplayed()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        close()

        open("Jonas Weber")
        onAllNodesWithText("Delete Mia", substring = true).assertCountEquals(0)
        close()
        open("Mia Kochmann")
    }

    @Test
    fun `Back goes from the confirmation to the student and from there to the class`() = onEveryHost {
        world.gradedStudentIds = setOf("mia")
        open("Mia Koch")
        tapDeleteStudent()
        onNodeWithText("Delete Mia Koch?").assertIsDisplayed()

        pressBack()
        nameField("Mia Koch").assertIsDisplayed()
        pressBack()

        assertClosed()
        assertEquals(0, leftScreenCount)
    }

    @Test
    fun `The x removes from the class and opens nothing`() = onEveryHost {
        onNodeWithContentDescription("Remove Mia Koch from 9b").performClick()
        assertClosed()

        row("Mia Koch").assertDoesNotExist()
        row("Jonas Weber").assertExists()
        assertEquals(listOf("jonas"), world.classes.value.first { it.id == "9b" }.studentIds)
    }

    @Test
    fun `A failed removal is said once, inside the student, and once on the class after closing`() = onEveryHost {
        world.failsToRemoveMembers = true
        open("Mia Koch")
        onNode(hasContentDescriptionInDialog("Remove Mia Koch from 9b")).performClick()
        waitForIdle()
        assertSaidOnce(SAVE_FAILED)
        onNode(hasText(SAVE_FAILED) and inDialog).assertExists()

        close()
        assertSaidOnce(SAVE_FAILED)
    }

    @Test
    fun `Removed from this class inside the view, the student stays open`() = onEveryHost {
        open("Mia Koch")
        onNode(hasContentDescriptionInDialog("Remove Mia Koch from 9b")).performClick()
        waitForIdle()

        nameField("Mia Koch").assertIsDisplayed()
        row("Mia Koch").assertDoesNotExist()
    }

    @Test
    fun `A deleted student closes the view, and the Undo brings back the row but not the view`() = onEveryHost {
        world.gradedStudentIds = emptySet()
        open("Mia Koch")
        tapDeleteStudent()

        assertClosed()
        row("Mia Koch").assertDoesNotExist()
        assertSaidOnce("Mia Koch deleted.")
        onNodeWithText("Undo").performClick()

        assertClosed()
        row("Mia Koch").assertExists()
    }

    @Test
    fun `A student with grades is deleted only after the confirmation, and Cancel returns to them`() = onEveryHost {
        world.gradedStudentIds = setOf("mia")
        open("Mia Koch")
        tapDeleteStudent()
        onAllNodes(isDialog()).assertCountEquals(1)
        onNodeWithText("Delete Mia Koch?").assertIsDisplayed()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        nameField("Mia Koch").assertIsDisplayed()

        tapDeleteStudent()
        tapDeleteStudent()

        assertClosed()
        row("Mia Koch").assertDoesNotExist()
        assertSaidOnce("Mia Koch deleted.")
    }

    @Test
    fun `The students of a class and the panel of All students are apart`() = run(WIDE, classesList) {
        open("Mia Koch")
        close()
        goTo("All students")
        onNodeWithText(PANEL_HINT).assertIsDisplayed()

        row("Jonas Weber").performClick()
        waitForIdle()
        onAllNodes(isDialog()).assertCountEquals(0)
        goTo("9b")
        onAllNodes(isDialog()).assertCountEquals(0)
        open("Mia Koch")
        close()

        goTo("All students")
        onNode(hasSetTextAction() and hasText("Jonas Weber")).assertIsDisplayed()
    }

    private fun ComposeUiTest.goTo(navItem: String) {
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText(navItem)).performClick()
        waitForIdle()
    }

    private fun hasContentDescriptionInDialog(description: String) =
        hasContentDescription(description) and inDialog

    private companion object {
        const val PHONE = 400
        const val WIDE = 1300
    }
}
