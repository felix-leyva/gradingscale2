package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddClassMembersUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddedClassMembers
import de.felixlf.gradingscale2.entities.usecases.classes.CreateClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RemovedClassMember
import de.felixlf.gradingscale2.entities.usecases.classes.RenameClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.SetClassArchivedUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.UndoAddClassMembersUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.classes.api.EditClassWindowEntry
import de.felixlf.gradingscale2.feature.classes.di.classesFeatureModule
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.resolveString
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.koinInject
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** "Edit class" over an evaluation, with the real module of the feature on one in-memory table of classes. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class EditClassWindowTest {
    private val classes = MutableStateFlow(ClassesTestFixtures.classes)
    private val storedName get() = classes.value.first { it.id == CLASS_ID }.name
    private val storedMembers get() = classes.value.first { it.id == CLASS_ID }.studentIds

    /** Set = a slow database: every rename waits for it. */
    private var renameGate: CompletableDeferred<Unit>? = null
    private val snackbarHostState = SnackbarHostState()
    private val appScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main) }

    private val evaluationScreen = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }
    private var isWindowOpen by mutableStateOf(true)
    private var showsClassPage by mutableStateOf(false)
    private var classId by mutableStateOf(CLASS_ID)

    private val koin = koinApplication().apply {
        koin.loadModules(
            listOf(
                classesFeatureModule,
                module {
                    single { snackbarHostState }
                    single<DispatcherProvider> {
                        object : DispatcherProvider {
                            override val main = Dispatchers.Main
                            override val immediate = Dispatchers.Main.immediate
                            override val io = Dispatchers.Main
                        }
                    }
                    single {
                        GetClassUseCase { id ->
                            classes.map { all ->
                                all.firstOrNull { it.id == id }?.let { ClassesTestFixtures.details(schoolClass = it, classes = all) }
                            }
                        }
                    }
                    single { GetClassesUseCase { classes.map { ClassesTestFixtures.summaries(it) } } }
                    single { GetStudentsUseCase { classes.map { ClassesTestFixtures.students(classes = it) } } }
                    single {
                        RenameClassUseCase { id, name ->
                            renameGate?.await()
                            change(id) { it.copy(name = name) }
                        }
                    }
                    single {
                        AddClassMembersUseCase { id, studentIds, _ ->
                            change(id) { it.copy(studentIds = it.studentIds.addingAll(studentIds)) }
                            Some(AddedClassMembers(id, studentIds.toPersistentList(), persistentListOf()))
                        }
                    }
                    single { UndoAddClassMembersUseCase { None } }
                    single {
                        RemoveClassMemberUseCase { id, studentId ->
                            change(id) { it.copy(studentIds = it.studentIds.removing(studentId)) }
                            RemovedClassMember(id, ClassesTestFixtures.mia).right()
                        }
                    }
                    single {
                        RestoreClassMemberUseCase { removed ->
                            change(CLASS_ID) { it.copy(studentIds = it.studentIds.adding(removed.student.id)) }
                        }
                    }
                    single {
                        // As the app's: it lives longer than the window, and it suspends until the snackbar is gone.
                        ShowTextSnackbarUseCase { message, onUndo ->
                            appScope.launch {
                                val undo = if (onUndo == null) null else "Undo"
                                val result = snackbarHostState.showSnackbar(
                                    message.resolveString(),
                                    undo,
                                    duration = SnackbarDuration.Indefinite,
                                )
                                if (result == SnackbarResult.ActionPerformed) onUndo?.invoke()
                            }
                        }
                    }
                    single { CreateClassUseCase { _, _ -> None } }
                    single { DeleteClassUseCase { error("not used") } }
                    single { SetClassArchivedUseCase { _, _ -> None } }
                    single { RestoreClassUseCase { None } }
                },
            ),
        )
    }

    private fun change(id: String, transform: (SchoolClass) -> SchoolClass): Option<Unit> {
        classes.update { all -> all.map { if (it.id == id) transform(it) else it } }
        return Some(Unit)
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        evaluationScreen.viewModelStore.clear()
        appScope.cancel()
        koin.close()
        Dispatchers.resetMain()
    }

    @Composable
    private fun Content() = KoinIsolatedContext(koin) {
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
        classes.value = ClassesTestFixtures.classes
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
        val gate = CompletableDeferred<Unit>().also { renameGate = it }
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
