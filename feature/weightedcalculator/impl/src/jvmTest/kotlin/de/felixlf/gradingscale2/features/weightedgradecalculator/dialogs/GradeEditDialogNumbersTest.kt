package de.felixlf.gradingscale2.features.weightedgradecalculator.dialogs

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlin.test.Test
import kotlin.test.assertEquals

/** The fields show rounded numbers and must neither store them nor disturb the typing. */
@OptIn(ExperimentalTestApi::class)
class GradeEditDialogNumbersTest : GradeEditDialogFixture() {
    @Test
    fun `opening, walking through the fields and saving keeps the exact numbers`() {
        ShownDecimals.entries.forEach { option ->
            decimals = option
            saved.clear()
            runDialog(percentage = EXACT, weight = 30.555) {
                listOf(PERCENTAGE, POINTS, TOTAL, PERCENTAGE).forEach { visit(it) }

                save()
                assertEquals(EXACT to 30.555, saved.single().let { it.percentage to it.weight }, "$option")
            }
        }
    }

    @Test
    fun `a half can be typed key by key into every field`() {
        ShownDecimals.entries.forEach { option ->
            decimals = option
            mapOf(PERCENTAGE to (0.005 to 30.0), POINTS to (0.5 / 30.0 to 30.0), TOTAL to (0.75 to 0.5)).forEach { (label, stored) ->
                saved.clear()
                runDialog(percentage = 0.75, weight = 30.0) {
                    typeKeyByKey(label, "0.5")

                    save()
                    assertEquals(stored, saved.single().let { it.percentage to it.weight }, "$label, $option")
                }
            }
        }
    }

    @Test
    fun `a typed number is kept exactly and shown rounded once it is left`() {
        decimals = ShownDecimals.Whole
        runDialog(percentage = 0.75, weight = 30.0) {
            typeKeyByKey(PERCENTAGE, "56.67")
            visit(TOTAL)
            field(PERCENTAGE).assertTextContains("57")
            field(POINTS).assertTextContains("17")

            save()
            assertEquals(0.5667, saved.single().percentage)
        }
    }

    @Test
    fun `a number beyond the limit stays until the field is left`() = runDialog(percentage = 0.75, weight = 30.0) {
        typeKeyByKey(PERCENTAGE, "150")
        visit(TOTAL)
        field(PERCENTAGE).assertTextContains("100")

        typeKeyByKey(TOTAL, "0")
        visit(PERCENTAGE)
        field(TOTAL).assertTextContains("0.01")
    }

    @Test
    fun `a text that is no number gives way to the old one`() = runDialog(percentage = 0.75, weight = 30.0) {
        mapOf(PERCENTAGE to "75", POINTS to "22.5", TOTAL to "30").forEach { (label, shown) ->
            field(label).requestFocus()
            field(label).performTextReplacement("")
            letPass()
            visit(if (label == TOTAL) PERCENTAGE else TOTAL)
            field(label).assertTextContains(shown)
        }

        save()
        assertEquals(0.75 to 30.0, saved.single().let { it.percentage to it.weight })
    }

    @Test
    fun `the open dialog follows other decimals`() = runDialog(percentage = EXACT, weight = 30.0) {
        field(PERCENTAGE).assertTextContains("56.67")
        onNodeWithText("C: 0–69.99%").assertExists()

        decimals = ShownDecimals.Whole
        letPass()

        field(PERCENTAGE).assertTextContains("57")
        onNodeWithText("C: 0–69%").assertExists()
        save()
        assertEquals(EXACT, saved.single().percentage)
    }

    private fun ComposeUiTest.typeKeyByKey(label: String, text: String) {
        field(label).requestFocus()
        text.indices.map { text.take(it + 1) }.forEach { typed ->
            field(label).performTextReplacement(typed)
            letPass()
            field(label).assertTextContains(typed)
        }
    }

    private fun ComposeUiTest.visit(label: String) {
        field(label).requestFocus()
        letPass()
    }

    private companion object {
        const val EXACT = 17.0 / 30.0
        const val PERCENTAGE = "Percentage"
        const val POINTS = "Score"
        const val TOTAL = "Weight"
    }
}
