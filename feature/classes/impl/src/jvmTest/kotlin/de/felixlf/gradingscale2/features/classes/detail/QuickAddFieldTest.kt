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

    /** Like ClassQuickAdd: an accepted add clears the query within the Enter itself. */
    private var clearsOnSubmit = false

    /** Runs after a cleared query or a new clear was composed, but before the field has followed. */
    private var beforeTheFieldIsReset: () -> Unit = {}

    private fun ComposeUiTest.showField() {
        setContent {
            LaunchedEffect(query, clearCount) { if (query.isEmpty()) beforeTheFieldIsReset() }
            QuickAddField(
                query = query,
                clearCount = clearCount,
                onQueryChange = { query = it },
                onSubmit = ::submit,
                placeholder = "Add a student",
                contentDescription = "Add a student to 9b",
            )
        }
        waitForIdle()
    }

    /** Like ClassQuickAdd: a blank query adds nobody. */
    private fun submit() {
        if (query.isBlank()) return
        submitted += query
        if (clearsOnSubmit) clearAfterAdd()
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
        assertEquals("x", fieldText())
        assertEquals("x", query)
    }

    @Test
    fun `a letter typed in the same frame as enter starts the next name`() = runComposeUiTest {
        clearsOnSubmit = true
        showField()
        onNode(hasSetTextAction()).performTextInput("Jo")
        waitForIdle()
        inOneFrame {
            pressEnter()
            type("K")
        }
        assertEquals("K", fieldText())
        assertEquals("K", query)

        inOneFrame { type("im") }
        inOneFrame { pressEnter() }
        assertEquals(listOf("Jo", "Kim"), submitted)
        assertEquals("", fieldText())
    }

    @Test
    fun `a failed add puts the name back and enter submits it again`() = runComposeUiTest {
        clearsOnSubmit = true
        showField()
        addPaula()
        assertEquals("", fieldText())

        inOneFrame { query = "Paula" }
        assertEquals("Paula", fieldText())
        inOneFrame { pressEnter() }
        assertEquals(listOf("Paula", "Paula"), submitted)
    }

    @Test
    fun `an add that fails between two compositions leaves the name in the field`() = runComposeUiTest {
        showField()
        onNode(hasSetTextAction()).performTextInput("Paula")
        waitForIdle()
        inOneFrame {
            pressEnter()
            clearAfterAdd()
            query = "Paula"
        }
        assertEquals("Paula", fieldText())
        assertEquals("Paula", query)
    }

    @Test
    fun `a click add does not cut the text behind an enter that added nobody`() = runComposeUiTest {
        showField()
        onNode(hasSetTextAction()).performTextInput("Jonas")
        waitForIdle()
        // Already in the class: nothing is cleared.
        inOneFrame { pressEnter() }
        onNode(hasSetTextAction()).performTextInput(" Berg")
        waitForIdle()

        inOneFrame { clearAfterAdd() }
        assertEquals("", fieldText())
        assertEquals("", query)
    }

    @Test
    fun `a name typed on after a rejected enter is not cut when its failed add puts it back`() = runComposeUiTest {
        showField()
        onNode(hasSetTextAction()).performTextInput("Jonas")
        waitForIdle()
        // Already in the class: nothing is cleared.
        inOneFrame { pressEnter() }
        onNode(hasSetTextAction()).performTextInput(" Berg")
        waitForIdle()

        // The new-student row: its add fails before the field has seen the cleared query.
        inOneFrame {
            clearAfterAdd()
            query = "Jonas Berg"
        }
        assertEquals("Jonas Berg", fieldText())
        assertEquals("Jonas Berg", query)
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
