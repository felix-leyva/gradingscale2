package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import kotlin.test.Test
import kotlin.test.assertEquals

/** Enter against the UIModel's [query], which hears of typed text and answers an add only a moment later. */
@OptIn(ExperimentalTestApi::class)
class QuickAddFieldTest {
    private var query by mutableStateOf("")
    private var clearCount by mutableIntStateOf(0)
    private val submitted = mutableListOf<String>()

    /** Runs after a cleared query or a new clear was composed, but before the field has followed. */
    private var beforeTheFieldIsReset: () -> Unit = {}

    private fun ComposeUiTest.showField() {
        setContent {
            LaunchedEffect(query, clearCount) { if (query.isEmpty()) beforeTheFieldIsReset() }
            QuickAddField(
                query = query,
                clearCount = clearCount,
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

    /** What the UIState shows once an add has cleared the query. */
    private fun clearAfterAdd() {
        query = ""
        clearCount++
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

    @Test
    fun `an add that starts and ends between two compositions still clears the field`() = runComposeUiTest {
        showField()
        inOneFrame {
            type("Paula")
            pressEnter()
            clearAfterAdd()
        }
        assertEquals("", fieldText())
        assertEquals("", query)

        inOneFrame {
            type("Paula")
            pressEnter()
        }
        assertEquals(listOf("Paula", "Paula"), submitted)
    }

    @Test
    fun `text typed after the send is kept when the add ends between two compositions`() = runComposeUiTest {
        showField()
        inOneFrame {
            beforeTheFieldIsReset = {
                beforeTheFieldIsReset = {}
                type("x")
            }
            type("Paula")
            pressEnter()
            clearAfterAdd()
        }
        assertEquals("Paulax", fieldText())
        assertEquals("Paulax", query)
    }

    @Test
    fun `deleting all text is sent although a late answer showed the query empty before`() = runComposeUiTest {
        var shown by mutableStateOf("")
        val sent = mutableListOf<String>()
        setContent {
            QuickAddField(
                query = shown,
                clearCount = 0,
                onQueryChange = { sent += it },
                onSubmit = {},
                placeholder = "Add a student",
                contentDescription = "Add a student to 9b",
            )
        }
        val field = onNode(hasSetTextAction())
        field.performTextInput("B")
        waitForIdle()
        shown = "B"
        waitForIdle()
        field.performTextClearance()
        waitForIdle()
        field.performTextInput("A")
        waitForIdle()
        shown = ""
        waitForIdle()
        shown = "A"
        waitForIdle()
        field.performTextClearance()
        waitForIdle()
        assertEquals(listOf("B", "", "A", ""), sent)
    }
}
