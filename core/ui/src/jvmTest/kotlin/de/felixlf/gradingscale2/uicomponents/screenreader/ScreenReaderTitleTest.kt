package de.felixlf.gradingscale2.uicomponents.screenreader

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import kotlin.test.Test

private const val FIRST = "First step"
private const val SECOND = "Second step"
private const val FIELD = "field"

/** TalkBack drops a focus that comes earlier: 550 ms for the window and 200 ms after its last event. */
private const val TOO_EARLY_MILLIS = 750L
private const val SETTLED_MILLIS = 1_500L

/** The keyboard starts to close this long after the new step. */
private const val STEP_MILLIS = 300L

@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class ScreenReaderTitleTest {
    private var title by mutableStateOf(FIRST)
    private var keyboardHeight by mutableStateOf(0)
    private val isFocusable = SemanticsMatcher.keyIsDefined(SemanticsProperties.Focused)

    private val insets = object : PlatformWindowInsets {
        override val ime get() = PlatformInsets(bottom = keyboardHeight)
    }

    private fun ComposeUiTest.showModal(layout: AdaptiveLayout, isScreenReaderOn: Boolean? = true) {
        title = FIRST
        keyboardHeight = 0
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalIsScreenReaderOn provides isScreenReaderOn, LocalPlatformWindowInsets provides insets) {
                AdaptiveModal(layout = layout, onDismissRequest = {}) {
                    key(title) {
                        Column {
                            Text(text = title, modifier = Modifier.screenReaderTitle())
                            TextField(value = "", onValueChange = {}, modifier = Modifier.testTag(FIELD))
                        }
                    }
                }
            }
        }
    }

    private fun forEveryLayout(test: ComposeUiTest.(AdaptiveLayout) -> Unit) =
        AdaptiveLayout.entries.forEach { layout -> runComposeUiTest { test(layout) } }

    private fun ComposeUiTest.goToSecondStep() {
        title = SECOND
        mainClock.advanceTimeByFrame()
    }

    private fun ComposeUiTest.focusField() = onNodeWithTag(FIELD).performSemanticsAction(SemanticsActions.RequestFocus)

    @Test
    fun anOpenedWindow_givesTheTitleTheFocus_onceTalkBackListens() = forEveryLayout { layout ->
        showModal(layout)

        mainClock.advanceTimeBy(TOO_EARLY_MILLIS)
        onNodeWithText(FIRST).assertIsNotFocused()

        mainClock.advanceTimeBy(SETTLED_MILLIS)
        onNodeWithText(FIRST).assertIsFocused()
    }

    @Test
    fun aNewStepInAnOpenWindow_givesItsTitleTheFocus_onceTalkBackListens() = forEveryLayout { layout ->
        showModal(layout)
        mainClock.advanceTimeBy(SETTLED_MILLIS)

        goToSecondStep()
        mainClock.advanceTimeBy(TOO_EARLY_MILLIS)
        onNodeWithText(SECOND).assertIsNotFocused()

        mainClock.advanceTimeBy(SETTLED_MILLIS)
        onNodeWithText(SECOND).assertIsFocused()
    }

    @Test
    fun aNewStepWhileTheKeyboardCloses_waitsForTheEndOfIt() = forEveryLayout { layout ->
        showModal(layout)
        mainClock.advanceTimeBy(SETTLED_MILLIS)
        keyboardHeight = 300
        mainClock.advanceTimeBy(SETTLED_MILLIS)

        goToSecondStep()
        mainClock.advanceTimeBy(STEP_MILLIS)
        keyboardHeight = 0
        mainClock.advanceTimeBy(TOO_EARLY_MILLIS)
        onNodeWithText(SECOND).assertIsNotFocused()

        mainClock.advanceTimeBy(SETTLED_MILLIS)
        onNodeWithText(SECOND).assertIsFocused()
    }

    @Test
    fun aFieldEnteredBefore_keepsTheFocus() = forEveryLayout { layout ->
        showModal(layout)
        mainClock.advanceTimeBy(TOO_EARLY_MILLIS)
        focusField()

        mainClock.advanceTimeBy(SETTLED_MILLIS)
        onNodeWithTag(FIELD).assertIsFocused()
        onNodeWithText(FIRST).assertIsNotFocused()
    }

    @Test
    fun aFieldEnteredInANewStep_keepsTheFocus() = forEveryLayout { layout ->
        showModal(layout)
        mainClock.advanceTimeBy(SETTLED_MILLIS)

        goToSecondStep()
        mainClock.advanceTimeBy(TOO_EARLY_MILLIS)
        focusField()

        mainClock.advanceTimeBy(SETTLED_MILLIS)
        onNodeWithTag(FIELD).assertIsFocused()
        onNodeWithText(SECOND).assertIsNotFocused()
    }

    @Test
    fun withoutAScreenReader_theTitleIsOnlyAHeading() = forEveryLayout { layout ->
        showModal(layout, isScreenReaderOn = null)
        mainClock.advanceTimeBy(SETTLED_MILLIS)

        onNodeWithText(FIRST).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        onNodeWithText(FIRST).assert(!isFocusable)
    }
}
