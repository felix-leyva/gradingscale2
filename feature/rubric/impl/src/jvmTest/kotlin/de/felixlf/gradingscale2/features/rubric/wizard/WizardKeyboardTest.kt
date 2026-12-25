package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.features.rubric.KeyboardTestPhone
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsPreviewData
import kotlin.test.Test
import kotlin.test.assertEquals

/** A phone on its side with the open keyboard: the wizard shows the field, and everything else again without a keyboard. */
@OptIn(ExperimentalTestApi::class)
class WizardKeyboardTest {
    private var name by mutableStateOf("Oral")
    private var overlay by mutableStateOf<WizardOverlay?>(null)
    private val commands = mutableListOf<CreateRubricCommand>()

    private val low = KeyboardTestPhone(640, 360, keyboard = 170)
    private val real = KeyboardTestPhone(640, 360, keyboard = 235)

    private val nameField = hasSetTextAction() and hasText("Oral", substring = true)
    private val subjectField = hasSetTextAction() and hasText("Spanish")

    /** The first and the last field of each step that has some on its page. */
    private val fieldsOfSteps = mapOf(
        WizardStep.Basics to listOf(nameField, subjectField),
        WizardStep.Criteria to listOf(
            hasSetTextAction() and hasText("Vocabulary"),
            hasSetTextAction() and hasText("Execution"),
        ),
        WizardStep.Levels to listOf(
            hasContentDescription("Name of level 1"),
            hasContentDescription("Level 3 starts at percent"),
        ),
    )

    @Composable
    private fun Wizard(step: WizardStep = WizardStep.Basics) = CreateRubricContent(
        uiState = if (step == WizardStep.Levels) {
            WizardPreviewData.state(step, levels = LevelsPreviewData.customDraft(70, 50, 23, 0))
        } else {
            WizardPreviewData.state(step, name = name)
        },
        layout = CriteriaTreeLayout.Phone,
        overlay = overlay,
        onCommand = {
            commands += it
            if (it is CreateRubricCommand.SetName) name = it.name
        },
        onOverlayChange = { overlay = it },
    )

    private fun ComposeUiTest.showsTitle() = onAllNodesWithText("New rubric").fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.showsNext() = onAllNodesWithText("Next").fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `Every step shows the field above the keyboard and its buttons without it`() = fieldsOfSteps.forEach { (step, fields) ->
        KeyboardTestPhone.sideways.forEach { phone ->
            fields.forEach { field ->
                phone.run({ Wizard(step) }) {
                    with(phone) {
                        focusField(field)
                        slideKeyboardTo()
                        assertSeesField()
                        assertEquals(false, showsNext(), "$phone")
                        slideKeyboardTo(0)
                        onNodeWithText("Next").assertIsDisplayed()
                        onNodeWithText("New rubric").assertIsDisplayed()
                        onNodeWithText("Step ${step.ordinal + 1} of 5", substring = true).assertIsDisplayed()
                    }
                }
            }
        }
    }

    @Test
    fun `What was typed before, during and after the keyboard slides in is complete`() = real.run({ Wizard() }) {
        with(real) {
            focusField(nameField)
            focusedText("Oral")
            type(" ex")
            slideKeyboardTo(100)
            type("am, ye")
            slideKeyboardTo()
            type("ar 9")
            slideKeyboardTo(0)
            focusedText("Oral exam, year 9")
            assertEquals("Oral exam, year 9", name)
        }
    }

    private fun ComposeUiTest.type(text: String) = onNode(nameField).performTextInput(text)

    private fun ComposeUiTest.focusedText(expected: String) = with(real) {
        assertEquals(expected, focusedField().config[SemanticsProperties.EditableText].text)
    }

    /** The strip of Gboard comes and goes while typing. */
    @Test
    fun `The title does not jump with the suggestion strip`() = real.run({ Wizard() }) {
        with(real) {
            focusField(nameField)
            slideKeyboardTo(170)
            assertEquals(true, showsTitle())
            listOf(235, 190, 235, 65).forEach {
                slideKeyboardTo(it)
                assertEquals(false, showsTitle(), "at $it dp")
            }
            slideKeyboardTo(64)
            assertEquals(true, showsTitle())
        }
    }

    @Test
    fun `A tap beside the fields closes the keyboard and Next is back`() = listOf(low, real).forEach { phone ->
        phone.run({ Wizard() }) {
            with(phone) {
                focusField(subjectField)
                slideKeyboardTo()
                tapCenterOf(onNodeWithText("Subject (optional)").fetchSemanticsNode())
                assertEquals(0, focusedFields())
                assertEquals(false, showsNext(), "$phone")
                slideKeyboardTo(0)
                onNodeWithText("Next").assertIsDisplayed()
            }
        }
    }

    @Test
    fun `A tap on another field never leaves the wizard without a focused field`() = low.run({ Wizard() }) {
        with(low) {
            focusField(nameField)
            slideKeyboardTo()
            onNode(subjectField).performScrollTo()
            settle()
            val position = onNode(subjectField).fetchSemanticsNode().boundsInRoot.center
            mainClock.autoAdvance = false
            onNode(isRoot()).performTouchInput { down(position) }
            assertOneFocusForFrames(2)
            onNode(isRoot()).performTouchInput { up() }
            assertOneFocusForFrames(10)
            mainClock.autoAdvance = true
            settle()
            assertEquals("Spanish", focusedField().config[SemanticsProperties.EditableText].text)
        }
    }

    private fun ComposeUiTest.assertOneFocusForFrames(frames: Int) = repeat(frames) { frame ->
        mainClock.advanceTimeByFrame()
        assertEquals(1, with(low) { focusedFields() }, "frame $frame")
    }

    @Test
    fun `A scroll closes nothing, and cross and scale work with one tap`() = low.run({ Wizard() }) {
        with(low) {
            focusField(nameField)
            slideKeyboardTo()
            onNode(isRoot()).performTouchInput {
                down(Offset(300f, 150f))
                repeat(8) { moveBy(Offset(0f, -8f)) }
                up()
            }
            settle()
            assertEquals(1, focusedFields())
            onNodeWithContentDescription("Cancel", substring = true).performClick()
            assertEquals(CreateRubricCommand.RequestClose, commands.last())
            onNodeWithText("Germany · Grundschule").performScrollTo().performClick()
            waitForIdle()
            assertEquals(WizardOverlay.ScalePicker, overlay)
        }
    }

    @Test
    fun `Upright the open keyboard hides nothing and a tap beside the field closes nothing`() {
        val phone = KeyboardTestPhone.upright
        phone.run({ Wizard() }) {
            with(phone) {
                focusField(nameField)
                slideKeyboardTo()
                assertEquals(true, showsTitle())
                assertEquals(true, showsNext())
                onNodeWithText("Step 1 of 5", substring = true).assertIsDisplayed()
                tapCenterOf(onNodeWithText("Rubric name").fetchSemanticsNode())
                assertEquals(1, focusedFields())
            }
        }
    }
}
