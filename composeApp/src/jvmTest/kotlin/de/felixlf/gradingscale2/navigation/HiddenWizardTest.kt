package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarHostState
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
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.classes.api.ClassesScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.NewClassWindowEntry
import de.felixlf.gradingscale2.feature.export.api.ClassExportWindowEntry
import de.felixlf.gradingscale2.feature.gradescales.api.GradeScalesScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.di.rubricFeatureModule
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.flowOf
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/** The real wizard with its real Koin module in a stack that is not displayed. */
@OptIn(ExperimentalTestApi::class)
class HiddenWizardTest {
    private val savedRubrics = mutableListOf<Rubric>()
    private val app = NavTestApp(
        listOf(
            rubricFeatureModule,
            module {
                single { SharingAvailability(isAvailable = false) }
                single { SnackbarHostState() }
                single<DispatcherProvider> { MainDispatchers }
                single { GetAllGradeScalesUseCase { flowOf(persistentListOf(TestGradeScales.first, TestGradeScales.second)) } }
                single { GetLastSelectedGradeScaleIdUseCase { null } }
                single { GetRubricsUseCase { flowOf(persistentListOf()) } }
                single { GetImportedItemsUseCase { flowOf(persistentListOf()) } }
                single {
                    UpsertRubricUseCase { rubric, _ ->
                        savedRubrics += rubric
                        Some("r1")
                    }
                }
                single { ShowSnackbarUseCase { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed } }
                single { ClassExportWindowEntry { _, _ -> } }
                single { GradeScalesScreenEntry { _, _, _, _, _ -> } }
                single { ClassesScreenEntry { _, _, _, _, _ -> } }
                single { NewClassWindowEntry { _, _ -> } }
            },
        ),
    )

    @Test
    fun `A tab change keeps the step and everything entered`() = app.run {
        enterNameAndOneCriterion()

        hide()
        show()

        assertStepTwo()
        saveAsDraftAndCheck()
    }

    @Test
    fun `The process ends once while the wizard is hidden`() = hiddenWhileTheProcessEnds(times = 1)

    @Test
    fun `The process ends twice while the wizard is hidden`() = hiddenWhileTheProcessEnds(times = 2)

    private fun hiddenWhileTheProcessEnds(times: Int) = app.run {
        enterNameAndOneCriterion()
        hide()

        repeat(times) { with(app) { endProcessAndReopen() } }
        onNodeWithText(STEP_2).assertDoesNotExist()
        show()

        assertStepTwo()
        saveAsDraftAndCheck()
    }

    @Test
    fun `A wizard closed while it was hidden opens empty`() = app.run {
        enterNameAndOneCriterion()
        hide()
        with(app) { navigate { close(CreateRubricRoute) } }

        openWizard()

        onNodeWithText("Step 1 of 5 · Basics").assertIsDisplayed()
        onNodeWithText("Essay").assertDoesNotExist()
    }

    private fun ComposeUiTest.openWizard() = with(app) {
        navigate {
            selectTab(Destinations.RubricsAndClasses)
            open(CreateRubricRoute)
        }
    }

    private fun ComposeUiTest.hide() {
        with(app) { navigate { selectPart(RubricPart.Classes) } }
        onNodeWithText(STEP_2).assertDoesNotExist()
    }

    private fun ComposeUiTest.show() = with(app) { navigate { selectPart(RubricPart.Rubrics) } }

    private fun ComposeUiTest.enterNameAndOneCriterion() {
        openWizard()
        onAllNodes(hasSetTextAction())[0].performTextReplacement("Essay")
        onNode(hasText("Next", substring = true) and hasClickAction()).performClick()
        onNode(hasText("Add criterion") or hasText("Add main criterion")).performClick()
        onNode(hasSetTextAction() and hasText("New criterion")).performTextReplacement("Structure")
        waitForIdle()
        assertStepTwo()
    }

    private fun ComposeUiTest.assertStepTwo() {
        onNodeWithText(STEP_2).assertIsDisplayed()
        onNode(hasSetTextAction() and hasText("Structure")).assertIsDisplayed()
    }

    private fun ComposeUiTest.saveAsDraftAndCheck() {
        onNodeWithContentDescription("Cancel").performClick()
        onNodeWithText("Save as draft").performClick()
        waitForIdle()
        assertEquals("Essay", savedRubrics.single().name)
        assertEquals(listOf("Structure"), savedRubrics.single().criteria.map { it.name })
        assertEquals(RubricPart.Rubrics, app.controller.current)
    }

    private companion object {
        const val STEP_2 = "Step 2 of 5 · Criteria"
    }
}
