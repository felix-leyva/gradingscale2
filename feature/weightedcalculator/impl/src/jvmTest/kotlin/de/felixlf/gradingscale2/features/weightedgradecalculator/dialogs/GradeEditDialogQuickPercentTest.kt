package de.felixlf.gradingscale2.features.weightedgradecalculator.dialogs

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlin.test.Test
import kotlin.test.assertEquals

/** The buttons write the text of the field too, because a state that does not change would leave it as it is. */
@OptIn(ExperimentalTestApi::class)
class GradeEditDialogQuickPercentTest : GradeEditDialogFixture() {
    @Test
    fun `a click fills the field, selects the button and is saved`() {
        mapOf("100%" to 1.0, "0%" to 0.0).forEach { (percentText, percentage) ->
            saved.clear()
            runDialog(percentage = 0.75) {
                quickButton(percentText).assertIsNotSelected()
                onNodeWithText("B: 70–84.99%").assertExists()

                click(percentText)

                field("Percentage").assertTextContains(percentText.removeSuffix("%"))
                quickButton(percentText).assertIsSelected()
                save()
                assertEquals(listOf(percentage), saved.map { it.percentage })
            }
        }
    }

    @Test
    fun `a cleared field gets its text back although the percentage was 100 already`() = runDialog(percentage = 1.0) {
        field("Percentage").requestFocus()
        field("Percentage").performTextClearance()
        letPass()

        click("100%")

        field("Percentage").assertTextContains("100")
        save()
        assertEquals(1.0, saved.single().percentage)
    }

    @Test
    fun `a typed number that nearly is 100 gives way to the button for good`() = runDialog(percentage = 0.75) {
        field("Percentage").requestFocus()
        field("Percentage").performTextReplacement("99.995")
        letPass()
        field("Percentage").assertTextContains("99.995")

        click("100%")
        field("Weight").requestFocus()
        letPass()

        field("Percentage").assertTextContains("100")
        save()
        assertEquals(1.0, saved.single().percentage)
    }

    @Test
    fun `typed points that nearly are the total give way to the button for good`() = runDialog(percentage = 1.0, weight = 1.0) {
        field("Score").requestFocus()
        field("Score").performTextReplacement("0.999")
        letPass()
        field("Score").assertTextContains("0.999")

        click("100%")
        field("Score").assertTextContains("1")
        field("Weight").requestFocus()
        letPass()

        field("Percentage").assertTextContains("100")
        field("Score").assertTextContains("1")
        save()
        assertEquals(1.0, saved.single().percentage)
    }

    @Test
    fun `typed points give way to the zero button`() = runDialog(percentage = 0.75) {
        field("Score").requestFocus()
        field("Score").performTextReplacement("1.5")
        letPass()

        click("0%")
        field("Weight").requestFocus()
        letPass()

        save()
        assertEquals(0.0, saved.single().percentage)
    }

    @Test
    fun `a second click keeps the value`() = runDialog(percentage = 0.75) {
        click("100%")
        click("100%")

        quickButton("100%").assertIsSelected()
        field("Percentage").assertTextContains("100")
        save()
        assertEquals(1.0, saved.single().percentage)
    }

    @Test
    fun `zero stays zero after a second click and a walk through the fields`() = runDialog(percentage = 0.75) {
        click("0%")
        click("0%")
        listOf("Score", "Weight", "Percentage").forEach {
            field(it).requestFocus()
            letPass()
        }

        field("Score").assertTextContains("0")
        save()
        assertEquals(0.0, saved.single().percentage)
    }

    @Test
    fun `all points of a total with a half do not raise it in whole numbers`() {
        decimals = ShownDecimals.Whole
        runDialog(percentage = 0.75, weight = 2.5) {
            click("100%")
            field("Score").assertTextContains("2.5")
            field("Score").requestFocus()
            letPass()

            save()
            assertEquals(1.0 to 2.5, saved.single().let { it.percentage to it.weight })
        }
    }

    @Test
    fun `the number of the button typed by hand counts once there are other points`() {
        decimals = ShownDecimals.Whole
        runDialog(percentage = 0.75, weight = 2.0) {
            click("0%")
            field("Percentage").requestFocus()
            field("Percentage").performTextReplacement("15")
            letPass()
            // 0.3 points, which read like those of the button.
            field("Score").assertTextContains("0")

            field("Score").requestFocus()
            field("Score").performTextClearance()
            letPass()
            field("Score").performTextReplacement("0")
            letPass()

            save()
            assertEquals(0.005, saved.single().percentage)
        }
    }
}
