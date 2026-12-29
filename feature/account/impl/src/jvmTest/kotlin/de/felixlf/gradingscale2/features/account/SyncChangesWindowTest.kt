package de.felixlf.gradingscale2.features.account

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIModelImpl
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.features.account.syncchanges.SyncChangesViewModel
import de.felixlf.gradingscale2.features.account.syncchanges.SyncChangesWindow
import de.felixlf.gradingscale2.features.account.syncchanges.previewRowKey
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The sheet or panel around the list, and "Send report", which needs the platform. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SyncChangesWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val refused = SyncNotice.NotAccepted(
        subject = previewRowKey(SyncCollectionType.Rubrics, "secret-row-id"),
        name = "Lena Hoffmann",
        evaluationName = "Term 1 oral",
        isDeletion = false,
        code = "RULES_DENIED",
    )
    private val notices = FakeSyncNotices(refused)
    private var dismissals = 0
    private var clicksBehind = 0
    private val opened = mutableListOf<String>()
    private var hasMailApp = true

    private val uriHandler = object : UriHandler {
        override fun openUri(uri: String) {
            require(hasMailApp) { "no mail app" }
            opened += uri
        }
    }

    private var isOpen by mutableStateOf(false)

    private val backKey = DirectNavigationEventInput()
    private val system = object : NavigationEventDispatcherOwner {
        override val navigationEventDispatcher = NavigationEventDispatcher().apply { addInput(backKey) }
    }

    private fun ComposeUiTest.show(railWidth: Dp?) {
        val viewModel = SyncChangesViewModel(
            SyncChangesUIModelImpl(CoroutineScope(Dispatchers.Unconfined + SupervisorJob()), notices, FakeSyncService()),
        )
        setContent {
            CompositionLocalProvider(LocalUriHandler provides uriHandler, LocalNavigationEventDispatcherOwner provides system) {
                AppTheme {
                    Box(Modifier.fillMaxSize()) {
                        Button(onClick = { isOpen = true }) { Text("Open the list") }
                        Button(onClick = { clicksBehind++ }, modifier = Modifier.align(Alignment.TopEnd)) { Text("Behind") }
                        if (isOpen) {
                            SyncChangesWindow(
                                railWidth = railWidth,
                                onDismiss = {
                                    dismissals++
                                    isOpen = false
                                },
                                onOpenRubric = {},
                                onOpenClass = {},
                                viewModel = viewModel,
                            )
                        }
                    }
                }
            }
        }
        onNodeWithText("Open the list").requestFocus().performClick()
        waitForIdle()
    }

    @Test
    fun withARail_itIsAPanelBesideIt() = runComposeUiTest {
        show(railWidth = 80.dp)

        onNode(isPopup()).assertExists()
        onNode(isDialog()).assertDoesNotExist()
        val left = onNodeWithText("What sync changed").fetchSemanticsNode().positionInWindow.x
        assertTrue(left >= 80f, "The panel starts beside the rail, not at $left")
    }

    @Test
    fun withoutARail_itIsASheet() = runComposeUiTest {
        show(railWidth = null)

        onNode(isDialog()).assertExists()
        onNode(isPopup()).assertDoesNotExist()
        onNodeWithText("What sync changed").assertExists()
    }

    @Test
    fun thePanelTakesTheFocus_andBackGivesItBack() = runComposeUiTest {
        show(railWidth = 80.dp)
        onNode(isFocused() and SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)).assertExists()

        runOnUiThread { backKey.backCompleted() }
        waitForIdle()

        assertEquals(1, dismissals)
        onNode(isPopup()).assertDoesNotExist()
        onNodeWithText("Open the list").assertIsFocused()
    }

    @Test
    fun aClickBesideThePanel_closesIt_andReachesNothingBehind() = runComposeUiTest {
        show(railWidth = 80.dp)

        onNodeWithText("Behind").performMouseInput { click(Offset(width / 2f, height / 2f)) }
        waitForIdle()

        assertEquals(1, dismissals)
        assertEquals(0, clicksBehind)
    }

    @Test
    fun sendReport_draftsAMailWithoutNamesOrRowIds() = runComposeUiTest {
        show(railWidth = 80.dp)

        onNodeWithText("Send report").performClick()
        waitForIdle()

        val mail = opened.single()
        assertTrue(mail.startsWith("mailto:gradingscaleapp@gmail.com?"), mail)
        assertTrue("rubrics" in mail && "RULES_DENIED" in mail, mail)
        listOf("Lena", "Hoffmann", "Term", "secret-row-id").forEach { assertTrue(it !in mail, "$it in $mail") }
    }

    @Test
    fun sendReportWithoutAMailApp_showsTheAddress() = runComposeUiTest {
        hasMailApp = false
        show(railWidth = null)

        onNodeWithText("Send report").performClick()
        waitForIdle()

        onNodeWithText("No mail app could be opened. You can write to gradingscaleapp@gmail.com.").assertExists()
    }
}
