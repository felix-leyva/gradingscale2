package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIModelImpl
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorSyncOff
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.EditedRubricSave
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import de.felixlf.gradingscale2.features.rubric.evaluations.FakeNewEvaluationUIModel
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationViewModel
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The real editor screen and UIModel when the screen is hidden. The clock of the UIModel never moves here, so the pause
 * in typing never ends: every write in these tests comes from hiding or showing the screen.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class EditorHiddenSaveTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val savedNames = mutableListOf<String>()
    private val saveResults = ArrayDeque<Option<EditedRubricSave>>()
    private val saved = Some(EditedRubricSave(removed = persistentListOf(), notRestored = persistentListOf()))
    private val app = TestLifecycleOwner()

    /** False while another tab takes the place of the editor; its ViewModel lives on. */
    private var isOnScreen by mutableStateOf(true)

    @BeforeTest
    fun setMain() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `The app goes to the background right after typing`() = runEditor {
        rename("Typed")
        assertEquals(emptyList(), savedNames)

        moveTo(Lifecycle.State.CREATED)

        assertEquals(listOf("Typed"), savedNames)
    }

    @Test
    fun `Another tab is opened right after typing`() = runEditor {
        rename("Typed")

        showEditor(false)

        assertEquals(listOf("Typed"), savedNames)
        showEditor(true)
        onNode(hasSetTextAction() and hasText("Typed")).assertExists()
        assertEquals(1, savedNames.size)
    }

    @Test
    fun `Nothing is written when nothing was changed`() = runEditor {
        moveTo(Lifecycle.State.CREATED)
        moveTo(Lifecycle.State.RESUMED)
        showEditor(false)
        showEditor(true)

        assertEquals(emptyList(), savedNames)
    }

    @Test
    fun `A copy that could not be saved while hidden is tried once more on return`() = runEditor {
        saveResults.addLast(None)
        rename("Typed")
        showEditor(false)
        assertEquals(1, savedNames.size)

        showEditor(true)

        assertEquals(listOf("Typed", "Typed"), savedNames)
        moveTo(Lifecycle.State.CREATED)
        assertEquals(2, savedNames.size)
    }

    private fun ComposeUiTest.rename(name: String) {
        onNode(hasSetTextAction() and hasText("Oral exam")).performTextReplacement(name)
        waitForIdle()
    }

    private fun ComposeUiTest.moveTo(state: Lifecycle.State) {
        runOnIdle { app.lifecycle.currentState = state }
        waitForIdle()
    }

    private fun ComposeUiTest.showEditor(show: Boolean) {
        isOnScreen = show
        waitForIdle()
    }

    private fun runEditor(block: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 400, height = 1000) {
        val koin = koinApplication { modules(module { single { SnackbarHostState() } }) }
        val viewModel = EditRubricViewModel(createUIModel())
        setContent {
            KoinIsolatedContext(koin) {
                CompositionLocalProvider(LocalLifecycleOwner provides app) {
                    AppTheme {
                        if (isOnScreen) {
                            EditRubricScreen(
                                rubricId = EditorTestFixtures.RUBRIC_ID,
                                onBack = {},
                                onOpenRubric = {},
                                onStartGrading = { _, _ -> },
                                newClassWindow = { _, _ -> },
                                viewModel = viewModel,
                                newEvaluationViewModel = NewEvaluationViewModel(FakeNewEvaluationUIModel()),
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()
        block()
        koin.close()
    }

    private fun createUIModel() = EditRubricUIModelImpl(
        scope = CoroutineScope(dispatcher),
        getRubric = { flowOf(EditorTestFixtures.storedRubric()) },
        getAllGradeScales = { flowOf(EditorTestFixtures.scales) },
        getRubricUsage = { flowOf(EditorTestFixtures.notUsed) },
        getCriteriaGradeCount = { flowOf(CriterionGradeCount(gradeCount = 0, studentCount = 0, evaluationCount = 0)) },
        saveEditedRubric = { _, rubric, _ ->
            savedNames += rubric.name
            saveResults.removeFirstOrNull() ?: saved
        },
        duplicateRubric = { _, _ -> None },
        deleteRubric = { error("not used") },
        canRestoreDeletedScale = { flowOf(false) },
        restoreDeletedScale = { _, _ -> error("not used") },
        combineWithStoredRubric = { _, _, _ -> None },
        editorSync = EditorSyncOff,
        showSnackbar = { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed },
        getSyncWord = { flowOf(SyncWord.Unsaid) },
    )

    private class TestLifecycleOwner : LifecycleOwner {
        @Suppress("VisibleForTests")
        override val lifecycle: LifecycleRegistry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }
}
