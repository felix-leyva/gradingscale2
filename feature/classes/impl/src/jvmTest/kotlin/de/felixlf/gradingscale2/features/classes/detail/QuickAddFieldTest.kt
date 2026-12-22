package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import kotlin.test.Test
import kotlin.test.assertEquals

/** Enter against the UIModel's [query], which hears of typed text and answers an add only a moment later. */
@OptIn(ExperimentalTestApi::class)
class QuickAddFieldTest {
    private var query by mutableStateOf("")
    private val submitted = mutableListOf<String>()

    /** Runs after the cleared query was composed, but before the field has followed. */
    private var beforeTheFieldIsReset: () -> Unit = {}

    private fun ComposeUiTest.showField() {
        setContent {
            LaunchedEffect(query) { if (query.isEmpty()) beforeTheFieldIsReset() }
            QuickAddField(
                query = query,
                onQueryChange = { query = it },
                // Like ClassQuickAdd: a blank query adds nobody.
                onSubmit = { if (query.isNotBlank()) submitted += query },
                placeholder = "Add a student",
                contentDescription = "Add a student to 9b",
            )
        }
        waitForIdle()
    }

    private fun ComposeUiTest.fieldText() =
        onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    /** One main-thread block: nothing is composed or reported in between. The node is found before, because that waits for idle. */
    private fun ComposeUiTest.inOneFrame(block: SemanticsConfiguration.() -> Unit) {
        val field = onNode(hasSetTextAction()).fetchSemanticsNode().config
        runOnUiThread { field.block() }
        waitForIdle()
    }

    private fun SemanticsConfiguration.type(text: String) {
        this[SemanticsActions.InsertTextAtCursor].action?.invoke(AnnotatedString(text))
    }

    private fun SemanticsConfiguration.pressEnter() {
        this[SemanticsActions.OnImeAction].action?.invoke()
    }

    private fun ComposeUiTest.addPaula() {
        onNode(hasSetTextAction()).performTextInput("Paula")
        waitForIdle()
        inOneFrame { pressEnter() }
        assertEquals(listOf("Paula"), submitted)
    }

    @Test
    fun `enter in the same frame as the last letter submits all and the field follows the clear`() = runComposeUiTest {
        showField()
        onNode(hasSetTextAction()).performTextInput("Paul")
        waitForIdle()
        inOneFrame {
            type("a")
            pressEnter()
        }
        assertEquals(listOf("Paula"), submitted)

        inOneFrame { query = "" }
        assertEquals("", query)
        assertEquals("", fieldText())
    }

    @Test
    fun `second enter right after the add ended submits nothing`() = runComposeUiTest {
        showField()
        addPaula()
        inOneFrame {
            query = ""
            pressEnter()
        }
        assertEquals(listOf("Paula"), submitted)
        assertEquals("", query)
        assertEquals("", fieldText())
    }

    @Test
    fun `second enter while the field has not followed the clear yet submits nothing`() = runComposeUiTest {
        showField()
        addPaula()
        inOneFrame {
            beforeTheFieldIsReset = {
                beforeTheFieldIsReset = {}
                pressEnter()
            }
            query = ""
        }
        assertEquals(listOf("Paula"), submitted)
        assertEquals("", query)
        assertEquals("", fieldText())
    }

    @Test
    fun `the same name typed again after the add is added again`() = runComposeUiTest {
        showField()
        addPaula()
        inOneFrame { query = "" }
        inOneFrame {
            type("Paula")
            pressEnter()
        }
        assertEquals(listOf("Paula", "Paula"), submitted)
    }

    @Test
    fun `typing right after the clear keeps every letter`() = runComposeUiTest {
        showField()
        addPaula()
        inOneFrame { query = "" }
        inOneFrame { "Ole".forEach { type(it.toString()) } }
        assertEquals("Ole", query)
        assertEquals("Ole", fieldText())
    }
}
