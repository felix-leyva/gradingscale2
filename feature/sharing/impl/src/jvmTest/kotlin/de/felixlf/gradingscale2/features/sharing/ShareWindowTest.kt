package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.sharing.FakeAcceptedRules
import de.felixlf.gradingscale2.entities.features.sharing.FakeSessionAccountService
import de.felixlf.gradingscale2.entities.features.sharing.FakeSharedCatalog
import de.felixlf.gradingscale2.entities.features.sharing.ShareFixtures
import de.felixlf.gradingscale2.entities.features.sharing.SharePublisher
import de.felixlf.gradingscale2.entities.features.sharing.ShareRulesGate
import de.felixlf.gradingscale2.entities.features.sharing.ShareSource
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.SharingRulesUIModelImpl
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.sharing.SharingRules
import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.feature.sharing.api.ShareTarget
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CompletableDeferred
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
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ShareWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val catalog = FakeSharedCatalog()
    private val snackbars = mutableListOf<UiText>()
    private val rules = FakeAcceptedRules()

    private fun viewModel(rubric: Rubric = ShareFixtures.rubric): ShareViewModel {
        val publisher = SharePublisher(
            catalog = catalog,
            showSnackbar = ShowTextSnackbarUseCase { message, _ -> snackbars += message },
            scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob()),
        )
        return ShareViewModel(
            ShareUIModelImpl(
                scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob()),
                source = ShareSource(
                    getRubric = GetRubricUseCase { flowOf(rubric) },
                    getGradeScale = GetGradeScaleByIdUseCase { flowOf(ShareFixtures.scale) },
                ),
                publisher = publisher,
                rules = ShareRulesGate(rules.get, rules.accept),
                accountService = FakeSessionAccountService(),
                defaultCountry = "DE",
            ),
        )
    }

    @Test
    fun fieldsAreNamedForScreenReaders_alsoWhenFilled() = runComposeUiTest {
        val viewModel = viewModel()
        setContent { AppTheme { ShareWindow(ShareTarget.Rubric("rubric"), {}, null, viewModel) } }
        waitForIdle()

        listOf("Name", "City (optional)", "Subject (optional)", "Shared by (optional)").forEach {
            onNodeWithContentDescription(it).assertExists()
        }
        onNodeWithText("Sign in").assertDoesNotExist()
    }

    @Test
    fun beforeTheFirstShare_theRulesStandBeforeTheForm() = runComposeUiTest {
        rules.version.value = null
        val viewModel = viewModel()
        setContent { AppTheme { ShareWindow(ShareTarget.Rubric("rubric"), {}, null, viewModel) } }
        waitForIdle()
        onNodeWithText("Sharing rules").assertExists()
        onNodeWithText("Share with everyone").assertDoesNotExist()
        onNodeWithText("The rules have changed").assertDoesNotExist()
        onNodeWithText("Close").assertDoesNotExist()

        onNodeWithText("Accept and continue").performScrollTo().performClick()
        waitForIdle()

        assertEquals(SharingRules.VERSION, rules.version.value)
        onNodeWithText("Share with everyone").assertExists()
        onNodeWithText("Accept and continue").assertDoesNotExist()
    }

    @Test
    fun cancellingTheRules_closesTheWindow_andSendsNothing() = runComposeUiTest {
        rules.version.value = SharingRules.VERSION - 1
        val viewModel = viewModel()
        var closed = 0
        setContent { AppTheme { ShareWindow(ShareTarget.Rubric("rubric"), { closed++ }, null, viewModel) } }
        waitForIdle()
        onNodeWithText("The rules have changed").assertExists()

        onNodeWithText("Cancel").performScrollTo().performClick()
        waitForIdle()

        assertEquals(1, closed)
        assertEquals(0, catalog.published.size)
        assertEquals(0, rules.writes)
    }

    @Test
    fun theFormNamesTheRules_andTheirLinkShowsThemToRead() = runComposeUiTest {
        val viewModel = viewModel()
        var closed = 0
        setContent { AppTheme { ShareWindow(ShareTarget.Rubric("rubric"), { closed++ }, null, viewModel) } }
        waitForIdle()
        onNodeWithText("Sharing rules").assertDoesNotExist()

        onNodeWithText("By sharing you accept the sharing rules.").performScrollTo().performFirstLinkClick()
        waitForIdle()

        onNodeWithText("Sharing rules").assertExists()
        onNodeWithText("Accept and continue").assertDoesNotExist()
        onNodeWithText("Close").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Sharing rules").assertDoesNotExist()
        onNodeWithText("Share with everyone").assertExists()
        assertEquals(0, closed)
    }

    @Test
    fun theRulesWindow_reportsTheAcceptanceOnceItIsStored() = runComposeUiTest {
        rules.version.value = null
        rules.isStoreBroken = true
        val viewModel = SharingRulesViewModel(
            SharingRulesUIModelImpl(CoroutineScope(Dispatchers.Unconfined + SupervisorJob()), rules.get, rules.accept),
        )
        var accepted = 0
        setContent { AppTheme { SharingRulesAcceptWindow({ accepted++ }, {}, viewModel) } }
        waitForIdle()

        onNodeWithText("Accept and continue").performScrollTo().performClick()
        waitForIdle()
        assertEquals(0, accepted)
        onNodeWithText("Accept and continue").assertIsEnabled()

        rules.isStoreBroken = false
        onNodeWithText("Accept and continue").performClick()
        waitForIdle()

        assertEquals(1, accepted)
    }

    @Test
    fun mySharedItemsIsReachedFromTheForm() = runComposeUiTest {
        val viewModel = viewModel()
        var opened = 0
        setContent {
            AppTheme { ShareWindow(ShareTarget.Rubric("rubric"), {}, null, viewModel, mySharedItems = { _, _ -> opened++ }) }
        }
        waitForIdle()

        onNodeWithText("My shared items").performScrollTo().performClick()
        waitForIdle()

        assertEquals(true, opened > 0)
    }

    @Test
    fun aListClosedDuringAStop_closesTheShareWindowToo() = runComposeUiTest {
        val viewModel = viewModel()
        var closed = 0
        var closeList: () -> Unit = {}
        var closeDuringStop: () -> Unit = {}
        setContent {
            AppTheme {
                ShareWindow(
                    target = ShareTarget.Rubric("rubric"),
                    onDismiss = { closed++ },
                    signInWindow = null,
                    viewModel = viewModel,
                    mySharedItems = { onDismissList, onDismissWhileStopping ->
                        closeList = onDismissList
                        closeDuringStop = onDismissWhileStopping
                    },
                )
            }
        }
        waitForIdle()
        onNodeWithText("My shared items").performScrollTo().performClick()
        waitForIdle()

        closeList()
        assertEquals(0, closed)
        closeDuringStop()

        assertEquals(1, closed)
    }

    @Test
    fun aTooLongName_isSaidAtItsField() = assertRefused(
        ShareFixtures.rubric.copy(name = "n".repeat(121)),
        "Use 1 to 120 characters.",
    )

    @Test
    fun aTooLongSubject_isSaidAtItsField() = assertRefused(
        ShareFixtures.rubric.copy(subject = "s".repeat(81)),
        "Use at most 80 characters.",
    )

    @Test
    fun aBlockedWord_isNamedWithWhereItIs() = assertRefused(
        ShareFixtures.rubric.copy(criteria = ShareFixtures.rubric.criteria.map { it.copy(name = "Shit") }.toPersistentList()),
        "“Shit” in the rubric can’t be shared. Change it there and try again.",
    )

    @Test
    fun rulesOnlyANewerAppCanShow_askForAnUpdate() {
        catalog.failure = SharingError.NewerApp

        assertRefused(ShareFixtures.rubric, "Update the app to share.")
    }

    @Test
    fun theDoneScreenSaysWhereToWriteToo() = runComposeUiTest {
        val viewModel = viewModel()
        setContent { AppTheme { ShareWindow(ShareTarget.Rubric("rubric"), {}, null, viewModel) } }
        waitForIdle()
        onNodeWithText("Share with everyone").performScrollTo().performClick()
        waitForIdle()

        onNodeWithText("Your copy is online").assertExists()
        onNodeWithText("Questions, or something to remove? Write to").assertExists()
        onNodeWithText("gradingscaleapp@gmail.com").assertExists()
    }

    @Test
    fun theFormSaysWhereToWrite() = runComposeUiTest {
        val viewModel = viewModel()
        setContent { AppTheme { ShareWindow(ShareTarget.Rubric("rubric"), {}, null, viewModel) } }
        waitForIdle()

        onNodeWithText("Questions, or something to remove? Write to").assertExists()
        onNodeWithText("gradingscaleapp@gmail.com").assertExists()
    }

    private fun assertRefused(rubric: Rubric, message: String) = runComposeUiTest {
        val viewModel = viewModel(rubric)
        setContent { AppTheme { ShareWindow(ShareTarget.Rubric("rubric"), {}, null, viewModel) } }
        waitForIdle()
        onNodeWithText(message, useUnmergedTree = true).assertDoesNotExist()

        onNodeWithText("Share with everyone").performScrollTo().performClick()
        waitForIdle()

        onNodeWithText(message, useUnmergedTree = true).assertExists()
    }

    /** The window can go away with its screen: the call still ends and says how. */
    @Test
    fun removingTheWindowWhileSending_reportsBySnackbar() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>().also { catalog.gate = it }
        val viewModel = viewModel()
        var isShown by mutableStateOf(true)
        setContent { AppTheme { if (isShown) ShareWindow(ShareTarget.Rubric("rubric"), {}, null, viewModel) } }
        waitForIdle()
        onNodeWithText("Share with everyone").performScrollTo().performClick()
        waitForIdle()

        isShown = false
        waitForIdle()
        assertEquals(0, snackbars.size)
        gate.complete(Unit)
        waitForIdle()

        assertEquals(1, catalog.published.size)
        assertEquals(1, snackbars.size)
    }
}
