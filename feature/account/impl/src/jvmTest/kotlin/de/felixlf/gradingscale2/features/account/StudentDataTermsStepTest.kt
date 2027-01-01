package de.felixlf.gradingscale2.features.account

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncCommand
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncUIState
import de.felixlf.gradingscale2.features.account.setup.StudentDataTermsStep
import de.felixlf.gradingscale2.features.account.setup.previewStudentDataTerms
import de.felixlf.gradingscale2.theme.AppTheme
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val PAGE = "https://gradingscale2.web.app/student-data-terms.html"
private const val LINK = "Terms for students’ data"

/** The step with the terms for students' data (#476) on a small phone: the link to them and both answers. */
@OptIn(ExperimentalTestApi::class)
class StudentDataTermsStepTest {
    private val opened = mutableListOf<String>()
    private val commands = mutableListOf<FirstSyncCommand>()
    private var hasBrowser = true
    private val languageBefore = Locale.getDefault()

    private val uriHandler = object : UriHandler {
        override fun openUri(uri: String) {
            opened += uri
            require(hasBrowser) { "nothing opens $uri" }
        }
    }

    @BeforeTest
    fun setUp() = Locale.setDefault(Locale.ENGLISH)

    @AfterTest
    fun tearDown() = Locale.setDefault(languageBefore)

    private fun onStep(
        uiState: FirstSyncUIState = FirstSyncUIState(),
        fontScale: Float = 1f,
        width: Int = 320,
        test: ComposeUiTest.() -> Unit,
    ) =
        runDesktopComposeUiTest(width = width, height = 640) {
            setContent {
                CompositionLocalProvider(
                    LocalUriHandler provides uriHandler,
                    LocalDensity provides Density(density = 1f, fontScale = fontScale),
                ) {
                    AppTheme { StudentDataTermsStep(previewStudentDataTerms, uiState) { commands += it } }
                }
            }
            waitForIdle()
            test()
        }

    private fun ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performScrollTo().assertIsDisplayed().performClick()
        waitForIdle()
    }

    @Test
    fun theLinkOpensThePartInTheLanguageOfTheApp() = mapOf(
        "en" to LINK,
        "de" to "Bedingungen für Schülerdaten",
        "es" to "Condiciones sobre los datos del alumnado",
    ).forEach { (language, link) ->
        opened.clear()
        Locale.setDefault(Locale.forLanguageTag(language))
        onStep {
            tap(link)

            assertEquals(listOf("$PAGE#$language"), opened)
            assertEquals(emptyList(), commands, "Reading accepts nothing")
        }
    }

    @Test
    fun withLargeText_everythingStaysInReach() = onStep(fontScale = 2f) {
        tap(LINK)
        tap("Accept and synchronise")
        tap("Not now")

        assertEquals(listOf("$PAGE#en"), opened)
        assertEquals(listOf(FirstSyncCommand.Continue, FirstSyncCommand.NotNow), commands)
    }

    /** A word wider than the phone is broken without a hyphen. */
    @Test
    fun withLargeTextOnAPhone_noWordOfTheTitleIsBroken() = mapOf(
        "en" to "Students’ data",
        "de" to "Daten Ihrer Schüler",
        "es" to "Datos del alumnado",
    ).forEach { (language, title) ->
        Locale.setDefault(Locale.forLanguageTag(language))
        onStep(fontScale = 2f, width = 390) {
            val layouts = mutableListOf<TextLayoutResult>()
            onNodeWithText(title).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }

            val layout = layouts.single()
            val lastOfLines = (0 until layout.lineCount - 1).map { title[layout.getLineEnd(it) - 1] }
            assertEquals(lastOfLines.map { ' ' }, lastOfLines, language)
        }
    }

    @Test
    fun aDeviceWithoutABrowser_staysOnTheStep() {
        hasBrowser = false
        onStep {
            tap(LINK)

            onNodeWithText(LINK).assertIsDisplayed()
        }
    }

    @Test
    fun whileTheAnswerRuns_notNowCannotBeTapped() = onStep(FirstSyncUIState(isBusy = true)) {
        onNodeWithText("Not now").performScrollTo().assertIsNotEnabled()
    }
}
