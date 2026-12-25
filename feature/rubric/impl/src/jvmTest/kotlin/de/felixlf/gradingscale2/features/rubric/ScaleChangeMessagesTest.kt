package de.felixlf.gradingscale2.features.rubric

import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIEvent
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import de.felixlf.gradingscale2.features.rubric.editor.scaleChangedMessage
import de.felixlf.gradingscale2.features.rubric.wizard.wizardDescriptorMessage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/** The numbers and names must land in the right places of the texts, also in the plural forms. */
class ScaleChangeMessagesTest {
    private fun editor(outcome: ScaleChangeOutcome) = runBlocking { scaleChangedMessage("KMK", outcome) }

    private fun wizard(outcome: ScaleChangeOutcome) =
        runBlocking { wizardDescriptorMessage(CreateRubricUIEvent.DescriptorsMoved(outcome)) }

    @Test
    fun editor_joined() {
        assertEquals(
            "Scale is now KMK. 1 descriptor had no grade of its own and was joined with another one. Check it.",
            editor(ScaleChangeOutcome.DescriptorsJoined(1)),
        )
        assertEquals(
            "Scale is now KMK. 10 descriptors had no grade of their own and were joined with others. Check them.",
            editor(ScaleChangeOutcome.DescriptorsJoined(10)),
        )
    }

    @Test
    fun editor_restored() = assertEquals(
        "Scale is now KMK. Descriptors you wrote earlier for it are back.",
        editor(ScaleChangeOutcome.DescriptorsRestored),
    )

    @Test
    fun gathered_isTheSameTextInBoth() {
        val expected = "The order of the old grades is unknown. All texts of a criterion are now in “15 (1+)”."
        assertEquals(expected, editor(ScaleChangeOutcome.DescriptorsGathered("15 (1+)")))
        assertEquals(expected, wizard(ScaleChangeOutcome.DescriptorsGathered("15 (1+)")))
    }

    @Test
    fun wizard_joinedAndRestored() {
        assertEquals(
            "1 descriptor had no level of its own and was joined with another one. Check it in step 4.",
            wizard(ScaleChangeOutcome.DescriptorsJoined(1)),
        )
        assertEquals(
            "2 descriptors had no level of their own and were joined with others. Check them in step 4.",
            wizard(ScaleChangeOutcome.DescriptorsJoined(2)),
        )
        assertEquals("Descriptors you wrote earlier for these levels are back.", wizard(ScaleChangeOutcome.DescriptorsRestored))
    }
}
