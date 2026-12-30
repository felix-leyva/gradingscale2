package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.sharing.FakeAcceptedRules
import de.felixlf.gradingscale2.entities.features.sharing.FakeSessionAccountService
import de.felixlf.gradingscale2.entities.features.sharing.FakeSharedCatalog
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.ShareFixtures
import de.felixlf.gradingscale2.entities.features.sharing.SharePublisher
import de.felixlf.gradingscale2.entities.features.sharing.ShareRulesGate
import de.felixlf.gradingscale2.entities.features.sharing.ShareSource
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.SharingCalls
import de.felixlf.gradingscale2.entities.features.sharing.SharingRulesUIModelImpl
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.feature.sharing.api.ShareTarget
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.screenreader.LocalIsScreenReaderOn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private const val SETTLED_MILLIS = 2_000L

/** Where TalkBack starts in the sharing rules and the share form, as a sheet and as a dialog; what it speaks, only a device shows. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SharingWindowsScreenReaderTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val rules = FakeAcceptedRules()

    private fun onPhoneAndDesktop(test: ComposeUiTest.() -> Unit) = listOf(400 to 800, 1_200 to 900).forEach { (width, height) ->
        val stored = rules.version.value
        runDesktopComposeUiTest(width = width, height = height, block = test)
        rules.version.value = stored
    }

    private fun ComposeUiTest.show(window: @Composable () -> Unit) {
        setContent { CompositionLocalProvider(LocalIsScreenReaderOn provides true) { AppTheme { window() } } }
        settle()
    }

    private fun ComposeUiTest.settle() {
        mainClock.advanceTimeBy(SETTLED_MILLIS)
        waitForIdle()
    }

    private fun ComposeUiTest.assertStartsAtTheRulesTitle() {
        onNodeWithText("Sharing rules")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            .assertIsFocused()
    }

    private fun ComposeUiTest.assertStartsAtTheFormTitle() {
        onNode(isHeading() and hasText("Share a copy of", substring = true)).assertIsFocused()
    }

    private fun shareViewModel(): ShareViewModel = ShareViewModel(
        ShareUIModelImpl(
            scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob()),
            source = ShareSource(
                getRubric = GetRubricUseCase { flowOf(ShareFixtures.rubric) },
                getGradeScale = GetGradeScaleByIdUseCase { flowOf(ShareFixtures.scale) },
            ),
            publisher = SharePublisher(
                catalog = FakeSharedCatalog(),
                showSnackbar = ShowTextSnackbarUseCase { _, _ -> },
                scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob()),
            ),
            rules = ShareRulesGate(rules.get, rules.accept),
            accountService = FakeSessionAccountService(),
            defaultCountry = "DE",
        ),
    )

    @Test
    fun theRulesToAccept_startAtTheirTitle() = onPhoneAndDesktop {
        rules.version.value = null
        val viewModel = SharingRulesViewModel(
            SharingRulesUIModelImpl(CoroutineScope(Dispatchers.Unconfined + SupervisorJob()), rules.get, rules.accept),
        )

        show { SharingRulesAcceptWindow(onAccepted = {}, onDismiss = {}, viewModel = viewModel) }

        assertStartsAtTheRulesTitle()
    }

    @Test
    fun theRulesToRead_startAtTheirTitle() = onPhoneAndDesktop {
        show { SharingRulesReadingWindow(onDismiss = {}) }

        assertStartsAtTheRulesTitle()
    }

    @Test
    fun theStepBeforeTheFirstShare_startsAtItsTitle() = onPhoneAndDesktop {
        rules.version.value = null
        val viewModel = shareViewModel()

        show { ShareWindow(ShareTarget.Rubric("rubric"), {}, null, viewModel) }

        assertStartsAtTheRulesTitle()
    }

    @Test
    fun theShareForm_startsAtItsTitle() = onPhoneAndDesktop {
        val viewModel = shareViewModel()

        show { ShareWindow(ShareTarget.Rubric("rubric"), {}, null, viewModel) }

        assertStartsAtTheFormTitle()
    }

    /** The focused step is gone then, so TalkBack has to be told where the form starts. */
    @Test
    fun acceptingTheRules_movesTalkBackToTheTitleOfTheForm() = onPhoneAndDesktop {
        rules.version.value = null
        val viewModel = shareViewModel()
        show { ShareWindow(ShareTarget.Rubric("rubric"), {}, null, viewModel) }
        assertStartsAtTheRulesTitle()

        onNodeWithText("Accept and continue").performScrollTo().performClick()
        settle()

        assertStartsAtTheFormTitle()
    }

    @Test
    fun theRulesOpenedFromTheShareForm_startAtTheirTitle() = onPhoneAndDesktop {
        val viewModel = shareViewModel()
        show { ShareWindow(ShareTarget.Rubric("rubric"), {}, null, viewModel) }

        onNodeWithText("By sharing you accept the sharing rules.").performScrollTo().performFirstLinkClick()
        settle()

        assertStartsAtTheRulesTitle()
    }

    @Test
    fun theReportOfAPerson_startsAtItsTitle() = onPhoneAndDesktop {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val viewModel = ReportViewModel(
            ReportUIModelImpl(scope, SharingCalls(FakeSharedCatalog(), ShowTextSnackbarUseCase { _, _ -> }, scope)),
        )

        show { PersonReportWindow(ModerationPreviewData.rubric, onDismiss = {}, viewModel = viewModel) }

        onNode(isHeading() and hasText("Report this person")).assertIsFocused()
    }

    @Test
    fun theQuestionBeforeABlock_startsAtItsTitle() = onPhoneAndDesktop {
        show { BlockQuestionWindow(SharedType.Rubrics, onBlock = {}, onDismiss = {}) }

        onNode(isHeading() and hasText("Block this person?")).assertIsFocused()
    }
}
