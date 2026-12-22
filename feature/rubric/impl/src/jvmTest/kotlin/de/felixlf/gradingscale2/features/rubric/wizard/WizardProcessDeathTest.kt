package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.compose.LocalSavedStateRegistryOwner
import androidx.savedstate.serialization.SavedStateConfiguration
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertRubricUseCase
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListRoute
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.koinInject
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The wizard with the real Koin module, inside the same navigation entries as in the app, before and after Android ended
 * the process. Proves that the UIModel factory and the ViewModel get the same SavedStateHandle.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class WizardProcessDeathTest {
    private val savedRubrics = mutableListOf<Rubric>()
    private val upsertRubric = UpsertRubricUseCase { rubric, _ ->
        savedRubrics += rubric
        Some("r1")
    }

    /** Null while no process runs. */
    private var process by mutableStateOf<WizardTestProcess?>(WizardTestProcess(savedState = null, upsertRubric = upsertRubric))

    @BeforeTest
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `The wizard comes back at the same step with everything entered`() = runApp {
        enterNameAndOneCriterion()

        endProcessAndReopen()

        onNodeWithText(STEP_2).assertIsDisplayed()
        onNode(hasSetTextAction() and hasText("Structure")).assertIsDisplayed()
        onNodeWithText("Back").performClick()
        onNode(hasSetTextAction() and hasText("Essay")).assertIsDisplayed()
    }

    /** The restored step is shown before the grading scales are loaded, which no wizard could reach before. */
    @Test
    fun `Each later step comes back on the phone and the rubric can be saved`() = eachLaterStepComesBack(widthDp = 400)

    @Test
    fun `Each later step comes back on wide screens and the rubric can be saved`() = eachLaterStepComesBack(widthDp = 1300)

    private fun eachLaterStepComesBack(widthDp: Int) = runApp(widthDp) {
        enterNameAndOneCriterion()
        listOf("Step 3 of 5 · Levels", "Step 4 of 5 · Descriptors", "Step 5 of 5 · Review").forEach { stepLine ->
            onNode(NEXT).performClick()
            endProcessAndReopen()
            onNodeWithText(stepLine).assertIsDisplayed()
        }

        onNodeWithText("Save rubric").performClick()
        waitForIdle()

        assertEquals("Essay", savedRubrics.single().name)
        onNodeWithText(NEW_WIZARD).performClick()
        assertEmptyWizard()
    }

    @Test
    fun `The wizard comes back after the process ended twice and saves everything`() = runApp {
        enterNameAndOneCriterion()

        endProcessAndReopen()
        endProcessAndReopen()
        saveAsDraft()

        assertEquals(listOf("Essay"), savedRubrics.map { it.name })
        assertEquals(listOf("Structure"), savedRubrics.single().criteria.map { it.name })
    }

    @Test
    fun `A new wizard is empty after the restored one was saved as draft`() = runApp {
        enterNameAndOneCriterion()
        endProcessAndReopen()
        saveAsDraft()

        onNodeWithText(NEW_WIZARD).performClick()

        assertEmptyWizard()
        endProcessAndReopen()
        assertEmptyWizard()
    }

    @Test
    fun `A new wizard is empty after the restored one was discarded`() = runApp {
        enterNameAndOneCriterion()
        endProcessAndReopen()
        onNodeWithContentDescription("Cancel").performClick()
        onNodeWithText("Discard").performClick()
        waitForIdle()

        onNodeWithText(NEW_WIZARD).performClick()

        assertEmptyWizard()
    }

    private fun ComposeUiTest.enterNameAndOneCriterion() {
        onNodeWithText(NEW_WIZARD).performClick()
        onAllNodes(hasSetTextAction())[0].performTextReplacement("Essay")
        onNode(NEXT).performClick()
        onNode(ADD_CRITERION).performClick()
        onNode(hasSetTextAction() and hasText("New criterion")).performTextReplacement("Structure")
        onNodeWithText(STEP_2).assertIsDisplayed()
        waitForIdle()
    }

    private fun ComposeUiTest.saveAsDraft() {
        onNodeWithContentDescription("Cancel").performClick()
        onNodeWithText("Save as draft").performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.assertEmptyWizard() {
        waitForIdle()
        onNodeWithText("Step 1 of 5 · Basics").assertIsDisplayed()
        onNodeWithText("Essay").assertDoesNotExist()
        onNode(NEXT).performClick()
        onNodeWithText("Structure").assertDoesNotExist()
        onNodeWithText("Back").performClick()
    }

    private fun ComposeUiTest.endProcessAndReopen() {
        val savedState = runOnIdle { checkNotNull(process).saveState() }
        endProcess()
        waitForIdle()
        process = WizardTestProcess(savedState = savedState, upsertRubric = upsertRubric)
        waitForIdle()
    }

    private fun endProcess() {
        val endedProcess = process
        process = null
        endedProcess?.end()
    }

    private fun runApp(widthDp: Int = 400, block: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = widthDp, height = 900) {
        setContent { process?.let { TestApp(it) } }
        waitForIdle()
        block()
        endProcess()
    }

    @Composable
    private fun TestApp(process: WizardTestProcess) = KoinIsolatedContext(process.koin) {
        CompositionLocalProvider(
            LocalLifecycleOwner provides process,
            LocalViewModelStoreOwner provides process,
            LocalSavedStateRegistryOwner provides process,
            LocalSaveableStateRegistry provides process.saveableStateRegistry,
        ) {
            AppTheme { TestNavHost() }
        }
    }

    /** Same decorators in the same order as MainNavHost. */
    @Composable
    private fun TestNavHost() {
        val backStack = rememberNavBackStack(navConfiguration, HOME)
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeAt(backStack.lastIndex) },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<EvaluationListRoute> {
                    TextButton(onClick = { backStack.add(CreateRubricRoute) }) { Text(NEW_WIZARD) }
                }
                entry<CreateRubricRoute> {
                    val close = { backStack.removeAt(backStack.lastIndex) }
                    koinInject<CreateRubricScreenEntry>()(Modifier, { close() }, { close() })
                }
            },
        )
    }

    private companion object {
        const val NEW_WIZARD = "New wizard"

        /** "Next" on the phone, "Next: Criteria" on wide screens. */
        val NEXT = hasText("Next", substring = true) and hasClickAction()
        val ADD_CRITERION = hasText("Add criterion") or hasText("Add main criterion")
        const val STEP_2 = "Step 2 of 5 · Criteria"
        val HOME = EvaluationListRoute(rubricId = "home")
        val navConfiguration = SavedStateConfiguration {
            serializersModule = SerializersModule {
                polymorphic(NavKey::class) {
                    subclass(CreateRubricRoute::class)
                    subclass(EvaluationListRoute::class)
                }
            }
        }
    }
}
