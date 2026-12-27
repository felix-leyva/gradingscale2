package de.felixlf.gradingscale2.account

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.uicomponents.export.LocalExportDataAction
import org.koin.compose.KoinIsolatedContext
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class AccountHostTest {
    private val account = AccountProbes().apply { isExpired = true }
    private var slots: AccountSlots? = null

    /** What the app around the host offers. */
    private var openExport: (() -> Unit)? = null
    private var exportsOpened = 0

    /** One run of the app; null while none runs. */
    private var process by mutableStateOf<Process?>(null)

    private class Process(modules: List<Module>, savedState: Map<String, List<Any?>>?) {
        val saveableStateRegistry = SaveableStateRegistry(restoredValues = savedState, canBeSaved = { true })

        /** loadModules, not modules(): the compiler plugin would ask for fakes of the whole app. */
        val koin = koinApplication().apply { koin.loadModules(modules) }
    }

    private fun switchedOn(savedState: Map<String, List<Any?>>? = null) = Process(listOf(account.entries, account.switchedOn), savedState)

    private fun switchedOff(savedState: Map<String, List<Any?>>? = null) =
        Process(listOf(accountTripwires, module { single { AccountFeatures(isEnabled = false) } }), savedState)

    private fun ComposeUiTest.start(started: Process) {
        process = started
        setContent {
            process?.let { running ->
                CompositionLocalProvider(
                    LocalSaveableStateRegistry provides running.saveableStateRegistry,
                    LocalExportDataAction provides openExport,
                ) {
                    KoinIsolatedContext(running.koin) { Host() }
                }
            }
        }
        waitForIdle()
    }

    @Composable
    private fun Host() = AccountHost { handedOver ->
        slots = handedOver
        Column {
            handedOver?.button?.invoke()
            handedOver?.railItem?.invoke(true)
            handedOver?.expiredNotice?.invoke(Modifier)
        }
    }

    /** Ends the process and starts another one with what it saved. */
    private fun ComposeUiTest.reopen(next: (Map<String, List<Any?>>) -> Process) {
        val savedState = runOnIdle { checkNotNull(process).saveableStateRegistry.performSave() }
        process = null
        waitForIdle()
        process = next(savedState)
        waitForIdle()
    }

    private fun ComposeUiTest.tap(tag: String) {
        onNodeWithTag(tag).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.assertWindows(count: Int) = onAllNodesWithTag(AccountProbes.WINDOW).assertCountEquals(count)

    @Test
    fun withTheSwitchOff_nothingIsHandedOverAndNothingIsAskedFor() = runComposeUiTest {
        start(switchedOff())

        assertNull(slots)
        assertWindows(0)
    }

    @Test
    fun withTheSwitchOff_aSavedOpenWindowStaysClosed() = runComposeUiTest {
        start(switchedOn())
        tap(AccountProbes.BUTTON)
        var savedState: Map<String, List<Any?>> = emptyMap()

        reopen {
            savedState = it
            switchedOff(it)
        }

        assertNull(slots)
        assertWindows(0)
        // The same state does open it with the switch on, so it is the switch that keeps it closed.
        reopen { switchedOn(savedState) }
        assertWindows(1)
    }

    @Test
    fun withTheSwitchOn_theWindowOpensFromEveryEntryAndClosesOnDismiss() = runComposeUiTest {
        start(switchedOn())
        assertNotNull(slots)
        assertWindows(0)

        listOf(AccountProbes.BUTTON, AccountProbes.RAIL_ITEM, AccountProbes.NOTICE).forEachIndexed { index, entry ->
            tap(entry)
            assertWindows(1)
            assertEquals(index + 1, account.createdWindows)

            runOnIdle { account.dismissWindow() }
            waitForIdle()
            assertWindows(0)
        }
    }

    @Test
    fun withTheSwitchOn_aSecondTapOpensNoSecondWindow() = runComposeUiTest {
        start(switchedOn())

        tap(AccountProbes.BUTTON)
        tap(AccountProbes.RAIL_ITEM)

        assertWindows(1)
        assertEquals(1, account.createdWindows)
    }

    @Test
    fun exportFromTheWindow_closesIt_andOpensTheExport() = runComposeUiTest {
        openExport = { exportsOpened++ }
        start(switchedOn())
        tap(AccountProbes.BUTTON)

        runOnIdle { checkNotNull(account.openExport).invoke() }
        waitForIdle()

        assertWindows(0)
        assertEquals(1, exportsOpened)
        tap(AccountProbes.BUTTON)
        assertWindows(1)
    }

    @Test
    fun withoutAnExport_theWindowOffersNone() = runComposeUiTest {
        start(switchedOn())

        tap(AccountProbes.BUTTON)

        assertNull(account.openExport)
    }

    @Test
    fun withTheSwitchOn_anOpenWindowComesBackAfterTheProcessEnded_andAClosedOneDoesNot() = runComposeUiTest {
        start(switchedOn())
        reopen(::switchedOn)
        assertWindows(0)

        tap(AccountProbes.NOTICE)
        reopen(::switchedOn)

        assertWindows(1)
    }
}
