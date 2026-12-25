package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIModelImpl
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardSnapshot
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The wizard says at once when another scale joined descriptors, and the message holds back no later event. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class, InternalComposeUiApi::class)
class WizardDescriptorSnackbarTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val snackbarHostState = SnackbarHostState()
    private var closedCount = 0
    private val storedScales = MutableStateFlow<ImmutableList<GradeScale>>(WizardTestFixtures.scales)

    @BeforeTest
    fun setMain() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `Another scale joins descriptors and the first one brings them back`() = runWizard { viewModel ->
        assertNull(message())

        choose(viewModel, WizardTestFixtures.kmk.id)
        assertEquals("12 descriptors had no level of their own and were joined with others. Check them in step 4.", message())
        assertNull(snackbarHostState.currentSnackbarData?.visuals?.actionLabel)

        choose(viewModel, WizardTestFixtures.grundschule.id)
        assertEquals("Descriptors you wrote earlier for these levels are back.", message())
    }

    @Test
    fun `The wizard closes while the message is showing`() = runWizard { viewModel ->
        choose(viewModel, WizardTestFixtures.kmk.id)

        viewModel.sendCommand(CreateRubricCommand.SaveDraft)
        waitForIdle()

        assertEquals(1, closedCount)
    }

    /** Phone, wide window, and a phone on its side, where little more than the buttons is left. */
    @Test
    fun `Next and Back work while the message is showing`() = listOf(400 to 800, 900 to 800, 640 to 360).forEach { (width, height) ->
        runWizard(width, height) { viewModel ->
            choose(viewModel, WizardTestFixtures.kmk.id)
            val shown = onNodeWithText(checkNotNull(message())).assertIsDisplayed().getUnclippedBoundsInRoot()
            val next = onNode(hasText("Next", substring = true) and hasClickAction())
            assertTrue(shown.bottom <= next.getUnclippedBoundsInRoot().top, "The message ends at ${shown.bottom} in $width x $height")

            next.performClick()
            waitForIdle()
            assertEquals(WizardStep.Criteria, viewModel.uiState.value.step, "$width x $height")
            onNodeWithText(checkNotNull(message())).assertIsDisplayed()

            onNode(hasText("Back") and hasClickAction()).performClick()
            waitForIdle()
            assertEquals(WizardStep.Basics, viewModel.uiState.value.step, "$width x $height")
        }
    }

    /** Both messages have the same place, so the later one has to replace the earlier one and not lie under it. */
    @Test
    fun `The Undo of a deleted criterion replaces the message and works`() = listOf(400 to 900, 1280 to 800).forEach { (width, height) ->
        runWizard(width, height) { viewModel ->
            val criteria = WizardTestFixtures.leafIds.take(5).map { Criterion(id = it, name = "Name $it", weight = 0.2) }.toPersistentList()
            viewModel.sendCommand(CreateRubricCommand.UpdateCriteria(criteria))
            choose(viewModel, WizardTestFixtures.kmk.id)
            viewModel.sendCommand(CreateRubricCommand.Next)
            waitForIdle()
            val joined = checkNotNull(message())
            onNodeWithText(joined).assertIsDisplayed()

            onNodeWithContentDescription("Delete Name range").performClick()
            waitForIdle()
            assertEquals(criteria.drop(1).map { it.id }, viewModel.uiState.value.criteria.map { it.id }, "$width x $height")
            onNodeWithText(joined).assertDoesNotExist()
            onNodeWithText("“Name range” deleted").assertIsDisplayed()

            onNodeWithText("Undo").performClick()
            waitForIdle()
            assertEquals(criteria, viewModel.uiState.value.criteria, "$width x $height")
        }
    }

    /** From KMK to Niedersachsen every text is only copied, which the wizard does not say. */
    @Test
    fun `A scale change without a message ends the one that is showing`() = runWizard { viewModel ->
        choose(viewModel, WizardTestFixtures.kmk.id)
        assertNotNull(message())

        onNodeWithText(WizardTestFixtures.kmk.gradeScaleName).performClick()
        waitForIdle()
        onNodeWithText(WizardTestFixtures.nds.gradeScaleName).performClick()
        waitForIdle()

        assertEquals(WizardTestFixtures.nds, viewModel.uiState.value.gradeScale)
        assertNull(message())
    }

    @Test
    fun `A change of the levels without a message ends the one that is showing`() = runWizard { viewModel ->
        choose(viewModel, WizardTestFixtures.kmk.id)
        repeat(2) { viewModel.sendCommand(CreateRubricCommand.Next) }
        waitForIdle()
        assertNotNull(message())

        onNodeWithText("One per grade").performClick()
        waitForIdle()

        assertTrue(viewModel.uiState.value.isGradeMode)
        assertNull(message())
    }

    /** The reproduction of #77 on the real screen, on the phone and on a wide window. */
    @Test
    fun `Custom levels in step 3 keep the descriptors of the grades`() = listOf(400, 1300).forEach { width ->
        runWizard(width) { viewModel ->
            repeat(2) { viewModel.sendCommand(CreateRubricCommand.Next) }
            waitForIdle()

            onNodeWithText("Custom levels").performClick()
            waitForIdle()

            assertEquals("12 descriptors had no level of their own and were joined with others. Check them in step 4.", message())
            onNode(hasText("Next", substring = true) and hasClickAction()).performClick()
            waitForIdle()
            assertEquals(WizardStep.Descriptors, viewModel.uiState.value.step)
            assertTrue(viewModel.uiState.value.emptyDescriptorCells.isEmpty(), "all 4 levels of the 6 criteria have a text")
            assertEquals(4, viewModel.uiState.value.levels.size)
        }
    }

    /** With the 8th grade the wizard changes to custom levels by itself, whatever step is shown. */
    @Test
    fun `A grade added in Grades List moves the descriptors and says so`() {
        listOf(0, 2, 3, 4).forEach { stepsAhead ->
            storedScales.value = persistentListOf(grundschuleWith(0.1))
            runWizard { viewModel ->
                repeat(stepsAhead) { viewModel.sendCommand(CreateRubricCommand.Next) }
                waitForIdle()
                assertNull(message())

                storedScales.value = persistentListOf(grundschuleWith(0.1, 0.05))
                waitForIdle()

                assertEquals("12 descriptors had no level of their own and were joined with others. Check them in step 4.", message())
                assertFalse(viewModel.uiState.value.isGradeMode)
                assertTrue(viewModel.uiState.value.emptyDescriptorCells.isEmpty())
            }
        }
    }

    /** While saving the wizard ignores every command, also the one that brings the levels. */
    @Test
    fun `A grade added during a save that fails still brings the levels`() {
        val failure = CompletableDeferred<Option<String>>()
        saveResult = failure
        storedScales.value = persistentListOf(grundschuleWith(0.1))
        runWizard { viewModel ->
            repeat(2) { viewModel.sendCommand(CreateRubricCommand.Next) }
            viewModel.sendCommand(CreateRubricCommand.SaveDraft)
            waitForIdle()
            storedScales.value = persistentListOf(grundschuleWith(0.1, 0.05))
            waitForIdle()
            assertTrue(viewModel.uiState.value.isSaving)
            assertTrue(viewModel.uiState.value.levels.isEmpty())

            failure.complete(None)
            waitForIdle()

            assertFalse(viewModel.uiState.value.isSaving)
            assertEquals(4, viewModel.uiState.value.levels.size)
            assertEquals("12 descriptors had no level of their own and were joined with others. Check them in step 4.", message())
            onNode(hasText("Next", substring = true) and hasClickAction()).performClick()
            waitForIdle()
            assertEquals(WizardStep.Descriptors, viewModel.uiState.value.step)
            assertTrue(viewModel.uiState.value.emptyDescriptorCells.isEmpty())
        }
    }

    /** On a phone on its side the message would lie over the only field; in a high window there is room for both. */
    @Test
    fun `In a low window the message waits until the keyboard is closed`() = listOf(true to 360, false to 800).forEach { (waits, height) ->
        runWizard(width = 640, height = height) { viewModel ->
            keyboardHeight = 200
            choose(viewModel, WizardTestFixtures.kmk.id)
            val text = checkNotNull(message())
            if (waits) onNodeWithText(text).assertDoesNotExist() else onNodeWithText(text).assertIsDisplayed()

            // Only the suggestion strip of a hardware keyboard.
            keyboardHeight = 64
            mainClock.advanceTimeBy(500)
            onNodeWithText(text).assertIsDisplayed()

            keyboardHeight = 0
            mainClock.advanceTimeBy(500)
            onNodeWithText(text).assertIsDisplayed()
        }
    }

    private fun message(): String? = snackbarHostState.currentSnackbarData?.visuals?.message

    private var keyboardHeight by mutableStateOf(0)

    private var saveResult: Deferred<Option<String>> = CompletableDeferred(Some("r1"))

    /** Grundschule, which has 6 grades, with one more for each of the [percentages]. */
    private fun grundschuleWith(vararg percentages: Double): GradeScale {
        val six = WizardTestFixtures.grundschule
        val added = percentages.map { six.grades[0].copy(namedGrade = "$it", percentage = it, uuid = "added-$it") }
        return six.copy(grades = six.grades.addingAll(added))
    }

    private fun runWizard(
        width: Int = 400,
        height: Int = 1000,
        block: ComposeUiTest.(CreateRubricViewModel) -> Unit,
    ) = runDesktopComposeUiTest(width = width, height = height) {
        val koin = koinApplication { modules(module { single { snackbarHostState } }) }
        val owner = ResumedOwner()
        val viewModel = CreateRubricViewModel(createUIModel(), SavedStateHandle())
        setContent {
            KoinIsolatedContext(koin) {
                CompositionLocalProvider(
                    LocalLifecycleOwner provides owner,
                    LocalPlatformWindowInsets provides Keyboard(keyboardHeight),
                    LocalDensity provides Density(1f),
                ) {
                    AppTheme { CreateRubricScreen(onClose = { closedCount++ }, onRubricSaved = {}, viewModel = viewModel) }
                }
            }
        }
        waitForIdle()
        block(viewModel)
        koin.close()
    }

    private fun ComposeUiTest.choose(viewModel: CreateRubricViewModel, gradeScaleId: String) {
        viewModel.sendCommand(CreateRubricCommand.SelectGradeScale(gradeScaleId))
        waitForIdle()
    }

    /** Grundschule with a descriptor for every grade of the 6 leaf criteria. */
    private fun createUIModel() = CreateRubricUIModelImpl(
        scope = CoroutineScope(dispatcher),
        getAllGradeScales = { storedScales },
        getLastSelectedGradeScaleId = { null },
        upsertRubric = { _, _ -> saveResult.await() },
        showSnackbar = { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed },
        restored = WizardSnapshot(
            draft = WizardTestFixtures.writtenSession().draft,
            step = WizardStep.Basics,
            fixedScale = WizardTestFixtures.grundschule,
            carryOverFrom = null,
        ),
    )

    private class Keyboard(height: Int) : PlatformWindowInsets {
        override val ime: PlatformInsets = PlatformInsets(bottom = height)
    }

    private class ResumedOwner : LifecycleOwner {
        @Suppress("VisibleForTests")
        override val lifecycle: LifecycleRegistry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }
}
