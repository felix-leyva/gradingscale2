package de.felixlf.gradingscale2.synchost

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.felixlf.gradingscale2.device.AppVisibilityState
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.ProbeScreens
import org.koin.compose.KoinIsolatedContext
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SyncHostTest {
    private val sync = RecordingSync()
    private val setup = RecordingSetup()
    private val visibility = AppVisibilityState(runsWhileHidden = false)
    private val switchedOn = module {
        single<SyncService> { sync }
        single<SyncSetup> { setup }
        single { visibility }
    }
    private val first = TestWindow()
    private val second = TestWindow()

    private fun ComposeUiTest.open(vararg windows: TestWindow, modules: Module = switchedOn) {
        val koin = koinApplication().apply { koin.loadModules(listOf(modules)) }
        setContent {
            KoinIsolatedContext(koin) {
                windows.filter { it.isComposed }.forEach { CompositionLocalProvider(LocalLifecycleOwner provides it) { SyncHost() } }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.assertVisibleAfter(expected: Boolean, message: String, change: () -> Unit) {
        runOnIdle(change)
        waitForIdle()
        assertEquals(expected, visibility.isVisible.value, message)
    }

    @Test
    fun the_app_is_visible_while_its_window_is_shown() = runComposeUiTest {
        open(first)
        assertEquals(false, visibility.isVisible.value)
        assertEquals(0, sync.starts)
        repeat(3) {
            assertVisibleAfter(true, "shown") { first.show() }
            assertVisibleAfter(false, "hidden") { first.hide() }
        }
    }

    @Test
    fun a_shown_window_starts_sync_and_the_first_sign_in() = runComposeUiTest {
        open(first)
        assertEquals(0, sync.starts)
        assertEquals(0, setup.starts)
        runOnIdle { first.show() }
        waitForIdle()
        assertEquals(1, sync.starts)
        assertEquals(1, setup.starts)
    }

    /** Hidden and then destroyed is one hide, not two: with two, the next window could not make the app visible again. */
    @Test
    fun a_window_that_was_hidden_and_destroyed_does_not_hide_the_next_one() = runComposeUiTest {
        second.isComposed = false
        open(first, second)
        assertVisibleAfter(true, "shown") { first.show() }
        assertVisibleAfter(false, "hidden") { first.hide() }
        assertVisibleAfter(false, "destroyed") { first.isComposed = false }
        assertVisibleAfter(false, "a new window, not shown yet") { second.isComposed = true }
        assertVisibleAfter(true, "the new window is shown") { second.show() }
    }

    @Test
    fun a_window_that_is_destroyed_while_it_is_shown_is_hidden() = runComposeUiTest {
        open(first)
        assertVisibleAfter(true, "shown") { first.show() }
        assertVisibleAfter(false, "destroyed") { first.isComposed = false }
    }

    /** Of two Android Activities the new one is shown before the old one is hidden. */
    @Test
    fun a_new_window_takes_over_without_a_gap() = runComposeUiTest {
        open(first, second)
        assertVisibleAfter(true, "the first") { first.show() }
        assertVisibleAfter(true, "both") { second.show() }
        assertVisibleAfter(true, "the second") { first.hide() }
        assertVisibleAfter(true, "the first is gone") { first.isComposed = false }
        assertVisibleAfter(false, "none") { second.hide() }
    }

    /** Without a binding for the first sign-in and the visibility: a build without sync must not even ask for them. */
    @Test
    fun without_sync_nothing_else_is_asked_for() = runComposeUiTest {
        first.show()
        open(first, modules = module { single<SyncService> { SyncOff } })
        assertEquals(false, visibility.isVisible.value)
    }

    @Test
    fun the_app_has_the_host() {
        NavTestApp(listOf(ProbeScreens().module, switchedOn)).run {
            assertEquals(1, sync.starts)
            assertEquals(1, setup.starts)
            assertEquals(true, visibility.isVisible.value)
        }
    }
}
