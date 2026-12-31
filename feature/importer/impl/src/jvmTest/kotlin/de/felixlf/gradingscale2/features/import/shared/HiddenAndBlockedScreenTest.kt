package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.screenreader.LocalIsScreenReaderOn
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private const val TITLE = "Hidden and blocked"

/** TalkBack drops a focus that comes earlier. */
private const val TOO_EARLY_MILLIS = 750L
private const val SETTLED_MILLIS = 1_500L

/** On a phone the screen is no modal, and TalkBack must still start at its title (#406). */
@OptIn(ExperimentalTestApi::class)
class HiddenAndBlockedScreenTest {
    private val deviceLocale = Locale.getDefault()
    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
    private val isFocusable = SemanticsMatcher.keyIsDefined(SemanticsProperties.Focused)

    @BeforeTest
    fun setEnglish() = Locale.setDefault(Locale.US)

    @AfterTest
    fun restoreLocale() = Locale.setDefault(deviceLocale)

    private fun screen(isScreenReaderOn: Boolean, block: ComposeUiTest.() -> Unit) = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalIsScreenReaderOn provides isScreenReaderOn) {
                AppTheme { HiddenAndBlockedScreen(SharedPreviewData.moderation, onCommand = {}, onBack = {}) }
            }
        }
        block()
    }

    @Test
    fun withAScreenReader_theTitleTakesTheFocus_onceTalkBackListens() = screen(isScreenReaderOn = true) {
        mainClock.advanceTimeBy(TOO_EARLY_MILLIS)
        onNodeWithText(TITLE).assert(isHeading)
        onNodeWithText(TITLE).assertIsNotFocused()

        mainClock.advanceTimeBy(SETTLED_MILLIS)
        onNodeWithText(TITLE).assertIsFocused()
    }

    @Test
    fun backEnteredBefore_keepsTheFocus() = screen(isScreenReaderOn = true) {
        mainClock.advanceTimeBy(TOO_EARLY_MILLIS)
        onNodeWithContentDescription("Back").performSemanticsAction(SemanticsActions.RequestFocus)

        mainClock.advanceTimeBy(SETTLED_MILLIS)
        onNodeWithContentDescription("Back").assertIsFocused()
        onNodeWithText(TITLE).assertIsNotFocused()
    }

    @Test
    fun withoutAScreenReader_theTitleIsOnlyAHeading() = screen(isScreenReaderOn = false) {
        mainClock.advanceTimeBy(SETTLED_MILLIS)

        onNodeWithText(TITLE).assert(isHeading)
        onNodeWithText(TITLE).assert(!isFocusable)
    }
}
