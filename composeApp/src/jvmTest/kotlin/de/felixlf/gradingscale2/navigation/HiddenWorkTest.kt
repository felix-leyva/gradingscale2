package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import arrow.core.Some
import de.felixlf.gradingscale2.core.presentation.di.presentationModule
import de.felixlf.gradingscale2.entities.usecases.DeleteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.SetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUsingScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricsUsingScale
import de.felixlf.gradingscale2.feature.gradescales.di.gradeScalesFeatureModule
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A wizard or an editor hidden by a tap on another tab or part (#68, AC-3): nothing is lost. The real app with the real
 * Grades List, where the teacher looks at another scale or deletes one meanwhile.
 */
@OptIn(ExperimentalTestApi::class)
class HiddenWorkTest {
    /** A new one for each run of the app. */
    private lateinit var world: EvaluationTestWorld

    /** After [EvaluationTestWorld.modules], whose Grades List is empty. */
    private fun gradesListModule() = module {
        single { GetRubricsUsingScaleUseCase { flowOf(RubricsUsingScale(persistentListOf(), persistentListOf())) } }
        single { GetGradeScaleByIdUseCase { id -> world.gradeScales.map { scales -> scales.firstOrNull { it.id == id } } } }
        single { SetLastSelectedGradeScaleIdUseCase { id -> Some(Unit).also { world.lastSelectedScaleId = id } } }
        single {
            DeleteGradeScaleUseCase { id ->
                Some(world.gradeScales.update { scales -> scales.filter { it.id != id }.toImmutableList() })
            }
        }
    }

    /** On a phone, where the descriptor is typed in a sheet, and on a desktop, where it is typed in the table. */
    private fun onPhoneAndDesktop(steps: PathSteps.(NavTestApp) -> Unit) =
        listOf(400 to 900, 1280 to 800).forEach { onWindow(it, steps) }

    private fun onWindow(window: Pair<Int, Int>, steps: PathSteps.(NavTestApp) -> Unit) {
        world = EvaluationTestWorld("Anna", "Ben").apply { lastSelectedScaleId = TestGradeScales.first.id }
        val app = NavTestApp(world.modules + listOf(presentationModule, gradeScalesFeatureModule, gradesListModule()))
        app.walk(window.first, window.second) { steps(app) }
    }

    private fun onPhone(steps: PathSteps.() -> Unit) {
        world = EvaluationTestWorld("Anna", "Ben")
        NavTestApp(world.modules).walk { steps() }
    }

    /** The teacher never picks a scale: the wizard has taken the one looked at last, "Scale first". */
    private fun PathSteps.writeOneDescriptorAtStepFour() {
        openWizard()
        fillWizardUpTo(step = 4)
        writeDescriptor()
    }

    private fun PathSteps.lookAtAnotherScale() {
        tapTab("Grades List")
        tap(test.onAllNodesWithText("Scale first").onFirst())
        tap(test.onAllNodesWithText("Scale second").onLast())
        assertEquals(TestGradeScales.second.id, world.lastSelectedScaleId)
    }

    private fun PathSteps.saveAndCheck(scaleId: String) {
        assertWizardStep(4)
        tap(test.onNode(hasText("Next", substring = true) and hasClickAction()))
        assertWizardStep(5)
        tapText("Save rubric")
        val saved = world.createdRubrics.single()
        assertEquals(WIZARD_RUBRIC, saved.name)
        assertEquals(listOf(WIZARD_CRITERION), saved.criteria.map { it.name })
        assertEquals(scaleId, saved.gradeScaleId)
        assertEquals(listOf(WIZARD_DESCRIPTOR), saved.descriptors.map { it.text })
        assertTitle(WIZARD_RUBRIC)
        assertLit(RubricPart.Rubrics)
    }

    @Test
    fun `A wizard hidden while another scale is looked at keeps its scale, its step and the descriptor`() =
        listOf(9_000L, 11_000L).forEach { hiddenMillis ->
            onPhoneAndDesktop {
                writeOneDescriptorAtStepFour()
                lookAtAnotherScale()
                letPass(hiddenMillis)
                tapTab("Rubrics & Classes")
                saveAndCheck(TestGradeScales.first.id)
            }
        }

    @Test
    fun `A wizard hidden behind each other tab and part comes back as it was`() = onPhoneAndDesktop {
        writeOneDescriptorAtStepFour()
        listOf("Calculator", "Weighted Calculator", "Import").forEach { tab ->
            tapTab(tab)
            letPass(11_000)
            tapTab("Rubrics & Classes")
            assertWizardStep(4)
        }
        listOf(RubricPart.Evaluations, RubricPart.Classes).forEach { part ->
            tapTab(part.name)
            letPass(11_000)
            assertAtList(part)
            tapTab("Rubrics")
            assertWizardStep(4)
        }
        saveAndCheck(TestGradeScales.first.id)
    }

    @Test
    fun `The scale of a hidden wizard is deleted - it asks for another one and keeps the text`() = listOf(
        1_000L,
        11_000L,
    ).forEach { hiddenMillis ->
        onPhoneAndDesktop {
            writeOneDescriptorAtStepFour()
            lookAtAnotherScale()
            world.gradeScales.update { scales -> scales.filter { it.id != TestGradeScales.first.id }.toImmutableList() }
            letPass(hiddenMillis)

            tapTab("Rubrics & Classes")

            assertWizardStep(1)
            test.onNodeWithText(SCALE_DELETED).assertIsDisplayed()
            test.onNode(hasSetTextAction() and hasText(WIZARD_RUBRIC)).assertIsDisplayed()
            test.onNode(hasText("Next", substring = true) and hasClickAction()).assertIsNotEnabled()
            assertEquals(emptyList(), world.createdRubrics.toList())

            chooseScale("Scale second")
            repeat(3) { tap(test.onNode(hasText("Next", substring = true) and hasClickAction())) }
            saveAndCheck(TestGradeScales.second.id)
        }
    }

    /** The way of the teacher on the phone: the menu of the scale, and the question. */
    @Test
    fun `The scale of a hidden wizard is deleted in Grades List`() = onWindow(400 to 900) {
        writeOneDescriptorAtStepFour()
        tapTab("Grades List")
        tapNamed("Grade scale options")
        tapText("Delete Grade Scale")
        tap(test.onNode(hasText("Delete") and hasClickAction() and hasAnyAncestor(isDialog())))
        assertEquals(listOf(TestGradeScales.second.id), world.gradeScales.value.map { it.id })
        letPass(11_000)

        tapTab("Rubrics & Classes")

        assertWizardStep(1)
        test.onNodeWithText(SCALE_DELETED).assertIsDisplayed()
        chooseScale("Scale second")
        repeat(3) { tap(test.onNode(hasText("Next", substring = true) and hasClickAction())) }
        saveAndCheck(TestGradeScales.second.id)
    }

    private fun PathSteps.chooseScale(name: String) {
        tapText("No grading scale")
        tap(test.onAllNodes(hasText(name, substring = true) and hasClickAction()).onLast())
        if (test.onAllNodes(isRoot()).fetchSemanticsNodes().size > 1) tapNamed("Close")
    }

    @Test
    fun `The process ends once or twice while the wizard is hidden`() = listOf(1, 2).forEach { times ->
        onPhoneAndDesktop { app ->
            writeOneDescriptorAtStepFour()
            tapTab("Calculator")
            letPass(11_000)
            repeat(times) { with(app) { test.endProcessAndReopen() } }
            assertEquals(Destinations.GradeScaleCalculator, state.tab)

            tapTab("Rubrics & Classes")

            saveAndCheck(TestGradeScales.first.id)
        }
    }

    private fun PathSteps.openEditorAndType() {
        tapTab("Rubrics & Classes")
        tapTab("Rubrics")
        tapText("Oral exam")
        test.onNode(hasSetTextAction() and hasText("Oral exam")).performTextReplacement(TYPED)
        // The pause in typing has not passed: nothing is written yet.
        assertEquals(emptyList(), world.savedRubrics.toList())
    }

    private fun PathSteps.assertEditorHasTheText() {
        assertTitle(TYPED)
        test.onNode(hasSetTextAction() and hasText(TYPED)).assertIsDisplayed()
    }

    @Test
    fun `An editor hidden right after typing is saved by the tap`() =
        listOf("Calculator", "Grades List", "Classes", "Evaluations").forEach { target ->
            onPhone {
                openEditorAndType()
                tapTab(target)
                assertEquals(listOf(TYPED), world.savedRubrics.map { it.name })

                letPass(11_000)
                if (target in RubricPart.entries.map { it.name }) tapTab("Rubrics") else tapTab("Rubrics & Classes")

                assertEditorHasTheText()
                assertEquals(1, world.savedRubrics.size, "nothing new to write")
            }
        }

    @Test
    fun `A save that fails while the editor is hidden keeps the text and is tried again on return`() = onPhone {
        openEditorAndType()
        world.failsToSave = true
        tapTab("Calculator")
        letPass(11_000)
        assertEquals(1, world.savedRubrics.size)

        world.failsToSave = false
        tapTab("Rubrics & Classes")

        assertEditorHasTheText()
        assertEquals(listOf(TYPED, TYPED), world.savedRubrics.map { it.name })
        assertEquals(TYPED, world.rubrics.value.single().name)
        test.onNode(hasText("Not saved", substring = true)).assertDoesNotExist()
    }

    @Test
    fun `A save that still fails on return says so and keeps the text`() = onPhone {
        openEditorAndType()
        world.failsToSave = true
        tapTab("Classes")
        tapTab("Rubrics")

        assertEditorHasTheText()
        test.onNode(hasText("Not saved", substring = true)).assertIsDisplayed()
        tapNamed("Back to rubrics")
        assertEditorHasTheText()
    }

    /** Back waits for the write; meanwhile the teacher goes elsewhere. The editor closes when it is shown again. */
    @Test
    fun `A slow save after Back does not pull the teacher out of another tab or part`() = listOf(
        "Calculator",
        "Classes",
    ).forEach { target ->
        onPhone {
            openEditorAndType()
            world.slowSave = CompletableDeferred()
            tapNamed("Back to rubrics")
            tapTab(target)
            val elsewhere = state

            test.runOnIdle { world.slowSave?.complete(Unit) }
            letPass(1_000)

            assertEquals(elsewhere, state)
            tapTab(if (target == "Classes") "Rubrics" else "Rubrics & Classes")
            assertAtList(RubricPart.Rubrics)
            assertEquals(TYPED, world.rubrics.value.single().name)
        }
    }

    @Test
    fun `A wizard saved while hidden opens as a rubric when it is shown again`() = listOf("Grades List", "Evaluations").forEach { target ->
        onPhone {
            openWizard()
            fillWizardUpTo(step = 5)
            world.slowSave = CompletableDeferred()
            tapText("Save rubric")
            tapTab(target)
            val elsewhere = state

            test.runOnIdle { world.slowSave?.complete(Unit) }
            letPass(1_000)

            assertEquals(elsewhere, state)
            tapTab(if (target == "Evaluations") "Rubrics" else "Rubrics & Classes")
            assertTitle(WIZARD_RUBRIC)
            assertEquals(1, world.createdRubrics.size)
            tapNamed("Back to rubrics")
            assertAtList(RubricPart.Rubrics)
        }
    }

    private companion object {
        const val TYPED = "Oral exam, spring"
        const val SCALE_DELETED = "The grading scale of this rubric was deleted. Choose another one."
    }
}
