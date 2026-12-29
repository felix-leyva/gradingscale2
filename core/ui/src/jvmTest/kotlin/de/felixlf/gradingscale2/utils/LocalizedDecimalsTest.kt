package de.felixlf.gradingscale2.utils

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val FIELD = "field"

@OptIn(ExperimentalTestApi::class)
class LocalizedDecimalsTest {
    @Test
    fun `every point of a number text takes the separator`() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDecimalSeparator provides ',') {
                Text("7.5".localizedDecimals())
                Text("8".localizedDecimals())
                Text("≥ 1.5 – 2.25".localizedDecimals())
            }
        }

        onNodeWithText("7,5").assertExists()
        onNodeWithText("8").assertExists()
        onNodeWithText("≥ 1,5 – 2,25").assertExists()
    }

    @Test
    fun `without a provider a text stays as it is`() = runComposeUiTest {
        setContent { Text("7.5".localizedDecimals()) }

        onNodeWithText("7.5").assertExists()
    }

    @Test
    fun `a numeric field shows the comma and keeps what was typed for the same number`() = runComposeUiTest {
        var external by mutableStateOf("86.5")
        val commits = mutableListOf<String>()
        setContent {
            CompositionLocalProvider(LocalDecimalSeparator provides ',') {
                val state = textFieldManager(externalFieldValue = external, delay = 0L, isNumeric = true) { commits += it }
                BasicTextField(state = state, modifier = Modifier.testTag(FIELD))
            }
        }
        waitForIdle()
        onNodeWithTag(FIELD).assertTextEquals("86,5")
        assertEquals(emptyList(), commits)

        onNodeWithTag(FIELD).performTextReplacement("85,")
        waitForIdle()
        external = "85"
        waitForIdle()

        onNodeWithTag(FIELD).assertTextEquals("85,")
        assertEquals(listOf("85,"), commits)

        external = "70.25"
        waitForIdle()
        onNodeWithTag(FIELD).assertTextEquals("70,25")
    }
}
