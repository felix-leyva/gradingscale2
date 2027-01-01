package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.sharing.FakeAcceptedRules
import de.felixlf.gradingscale2.entities.features.sharing.FakeSharedCatalog
import de.felixlf.gradingscale2.entities.features.sharing.OwnShares
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.SharingCalls
import de.felixlf.gradingscale2.entities.features.sharing.SharingRulesCommand
import de.felixlf.gradingscale2.entities.features.sharing.SharingRulesUIModelImpl
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val PAGE = "https://gradingscale2.web.app/sharing-terms.html"
private const val RULES_LINK = "How we check, and how to complain"
private const val REPORT_LINK = "Report illegal content by email"

/**
 * The link to the page with the terms (#467) in every sharing window that has it. A window brings its own [UriHandler], so
 * the taps are tested in the bodies, which the windows draw with the same view models.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SharingTermsLinkTest {
    private val catalog = FakeSharedCatalog()
    private val rules = FakeAcceptedRules()
    private val events = mutableListOf<String>()
    private val opened = mutableListOf<String>()
    private var hasBrowser = true
    private val languageBefore = Locale.getDefault()

    private val uriHandler = object : UriHandler {
        override fun openUri(uri: String) {
            opened += uri
            require(hasBrowser) { "nothing opens $uri" }
        }
    }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        Locale.setDefault(Locale.ENGLISH)
    }

    @AfterTest
    fun tearDown() {
        Locale.setDefault(languageBefore)
        Dispatchers.resetMain()
    }

    private fun onPhoneAndDesktop(test: ComposeUiTest.(AdaptiveLayout) -> Unit) =
        listOf(400 to AdaptiveLayout.Phone, 1_200 to AdaptiveLayout.Desktop).forEach { (width, layout) ->
            events.clear()
            opened.clear()
            runDesktopComposeUiTest(width = width, height = 900) { test(layout) }
        }

    private fun ComposeUiTest.show(content: @Composable () -> Unit) {
        setContent { CompositionLocalProvider(LocalUriHandler provides uriHandler) { AppTheme { content() } } }
        waitForIdle()
    }

    private fun rulesViewModel(): SharingRulesViewModel {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        return SharingRulesViewModel(SharingRulesUIModelImpl(scope, rules.get, rules.accept))
    }

    private fun ComposeUiTest.showRulesStep(layout: AdaptiveLayout) {
        val viewModel = rulesViewModel()
        show {
            val uiState by viewModel.uiState.collectAsState()
            SharingRulesContent(
                layout = layout,
                onDismiss = { events += "closed" },
                onAccept = { viewModel.sendCommand(SharingRulesCommand.Accept) },
                hasChanged = uiState.hasChanged,
            )
        }
    }

    private fun reportViewModel(): ReportViewModel {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val calls = SharingCalls(catalog, ShowTextSnackbarUseCase { _, _ -> events += "snackbar" }, scope)
        return ReportViewModel(ReportUIModelImpl(scope, calls))
    }

    private fun ComposeUiTest.tap(link: String) {
        onNodeWithText(link).performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.assertRulesStepIsUntouched() {
        onNodeWithText("Accept and continue").performScrollTo().assertIsDisplayed().assertIsEnabled()
        assertEquals(emptyList(), events)
        assertEquals(0, rules.writes)
    }

    @Test
    fun everyWindowHasItsLink() {
        val windows: List<Pair<String, @Composable () -> Unit>> = listOf(
            RULES_LINK to { SharingRulesAcceptWindow({}, {}, remember { rulesViewModel() }) },
            RULES_LINK to { SharingRulesReadingWindow(onDismiss = {}) },
            REPORT_LINK to { ReportWindow(OwnShares.first.id, SharedType.Rubrics, {}, remember { reportViewModel() }) },
            REPORT_LINK to { PersonReportWindow(ModerationPreviewData.rubric, {}, remember { reportViewModel() }) },
        )
        windows.forEach { (link, window) ->
            onPhoneAndDesktop {
                show(window)

                onNodeWithText(link).performScrollTo().assertIsDisplayed()
            }
        }
    }

    @Test
    fun theStepBeforeSharing_leadsToTheTerms_andStaysUnaccepted() = onPhoneAndDesktop { layout ->
        rules.version.value = null
        showRulesStep(layout)

        tap(RULES_LINK)

        assertEquals(listOf("$PAGE#en"), opened)
        assertRulesStepIsUntouched()
    }

    @Test
    fun changedRules_leadToTheTermsToo() = onPhoneAndDesktop { layout ->
        rules.version.value = 0
        showRulesStep(layout)
        onNodeWithText("The rules have changed").assertExists()

        tap(RULES_LINK)

        assertEquals(listOf("$PAGE#en"), opened)
        assertRulesStepIsUntouched()
    }

    @Test
    fun theRulesToRead_leadToTheTerms() = onPhoneAndDesktop { layout ->
        show { SharingRulesContent(layout, onDismiss = { events += "closed" }, onAccept = null) }

        tap(RULES_LINK)

        assertEquals(listOf("$PAGE#en"), opened)
        assertEquals(emptyList(), events)
    }

    @Test
    fun theReportOfAnItem_leadsToTheReportByEmail_andKeepsTheReason() = onPhoneAndDesktop {
        val viewModel = reportViewModel()
        show {
            val uiState by viewModel.uiState.collectAsState()
            ReportContent(uiState, OwnShares.first.id, SharedType.Rubrics, viewModel::sendCommand, { events += "closed" })
        }

        assertTheReportStays()

        assertEquals(emptyList(), catalog.reports)
    }

    @Test
    fun theReportOfAPerson_leadsToTheReportByEmail_andKeepsTheReason() = onPhoneAndDesktop { layout ->
        val viewModel = reportViewModel()
        show {
            val uiState by viewModel.uiState.collectAsState()
            PersonReportContent(uiState, ModerationPreviewData.rubric, layout, viewModel::sendCommand, { events += "closed" })
        }

        assertTheReportStays()

        assertEquals(emptyList(), catalog.personReports)
    }

    /** "Send report" is on only with a reason, so it tells that the chosen one is still there. */
    private fun ComposeUiTest.assertTheReportStays() {
        onNodeWithText("Something else").performScrollTo().performClick()

        tap(REPORT_LINK)

        assertEquals(listOf("$PAGE#report-en"), opened)
        assertEquals(emptyList(), events)
        onNodeWithText("Send report").performScrollTo().assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun aDeviceWithoutABrowser_staysInTheWindow() = onPhoneAndDesktop { layout ->
        hasBrowser = false
        rules.version.value = null
        showRulesStep(layout)

        tap(RULES_LINK)

        assertEquals(listOf("$PAGE#en"), opened)
        assertRulesStepIsUntouched()
    }

    @Test
    fun theLinkOpensThePartInTheLanguageOfTheApp() {
        mapOf("de" to "Illegale Inhalte per E-Mail melden", "es" to "Denunciar contenido ilegal por correo").forEach { (language, link) ->
            Locale.setDefault(Locale.forLanguageTag(language))
            onPhoneAndDesktop {
                show { SharingTermsLink(SharingTermsPart.Report) }

                onNodeWithText(link).performClick()

                assertEquals(listOf("$PAGE#report-$language"), opened)
            }
        }
    }
}
