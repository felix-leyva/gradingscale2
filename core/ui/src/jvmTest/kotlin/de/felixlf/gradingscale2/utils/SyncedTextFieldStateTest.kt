package de.felixlf.gradingscale2.utils

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val FIELD = "field"

@OptIn(ExperimentalTestApi::class)
class SyncedTextFieldStateTest {
    private var value by mutableStateOf("")
    private val edits = mutableListOf<String>()

    private fun ComposeUiTest.showField() = setContent {
        BasicTextField(state = rememberSyncedTextFieldState(value, { edits += it }), modifier = Modifier.testTag(FIELD))
    }

    private fun ComposeUiTest.type(text: String) {
        onNodeWithTag(FIELD).performTextInput(text)
        waitForIdle()
    }

    private fun ComposeUiTest.answer(text: String) {
        value = text
        waitForIdle()
    }

    @Test
    fun `answers that arrive late never delete typed letters`() = runComposeUiTest {
        showField()

        "Pau".forEach { type(it.toString()) }
        answer("P")
        onNodeWithTag(FIELD).assertTextEquals("Pau")
        type("l")
        answer("Pa")
        answer("Paul")

        onNodeWithTag(FIELD).assertTextEquals("Paul")
        assertEquals(listOf("P", "Pa", "Pau", "Paul"), edits)
    }

    @Test
    fun `an external change is shown and not sent back`() = runComposeUiTest {
        showField()

        type("Mia")
        answer("Mia")
        answer("")
        onNodeWithTag(FIELD).assertTextEquals("")
        type("Leo")

        onNodeWithTag(FIELD).assertTextEquals("Leo")
        assertEquals(listOf("Mia", "Leo"), edits)
    }

    /** The exact percentage in grading: the field gets the localized value, the parser takes both separators. */
    @Test
    fun `a point typed where the app writes a comma is not rewritten by late answers`() = runComposeUiTest {
        setContent {
            val state = rememberSyncedTextFieldState(value, { edits += it }) { it.replace(',', '.') }
            BasicTextField(state = state, modifier = Modifier.testTag(FIELD))
        }

        listOf("7", "2", ".", "5").forEach { type(it) }
        listOf("7", "72", "72,").forEach { answer(it) }

        onNodeWithTag(FIELD).assertTextEquals("72.5")
        answer("72,5")
        onNodeWithTag(FIELD).assertTextEquals("72.5")
        assertEquals(listOf("7", "72", "72.", "72.5"), edits)
    }
}
