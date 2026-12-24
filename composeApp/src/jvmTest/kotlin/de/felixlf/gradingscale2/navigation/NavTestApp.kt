package de.felixlf.gradingscale2.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.savedstate.compose.LocalSavedStateRegistryOwner
import de.felixlf.gradingscale2.AppState
import de.felixlf.gradingscale2.LocalAppState
import de.felixlf.gradingscale2.scaffold.AppNavigationSuite
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.core.module.Module

/**
 * App(), by default without the bars, so a test can also change the tab above a deeper screen, where the app hides the
 * bars. [showsBars] = with them, for tests that go the ways of a user.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalSharedTransitionApi::class, ExperimentalCoroutinesApi::class)
internal class NavTestApp(private val modules: List<Module>, private val showsBars: Boolean = false) {
    /** Null while no process runs. */
    private var process by mutableStateOf<NavTestProcess?>(NavTestProcess(modules))

    /** Of the running process. */
    lateinit var controller: AppNavController
        private set

    fun run(widthDp: Int = 400, heightDp: Int = 900, fontScale: Float = 1f, block: ComposeUiTest.() -> Unit) {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            runDesktopComposeUiTest(width = widthDp, height = heightDp) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) { process?.let { Content(it) } }
                }
                waitForIdle()
                block()
                endProcess()
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    /** Changes the place and waits until its screen is there. */
    fun ComposeUiTest.navigate(change: AppNavController.() -> Unit) {
        runOnIdle { controller.change() }
        waitForIdle()
    }

    /** [changeSavedState] stands for what another app version wrote. */
    fun ComposeUiTest.endProcessAndReopen(
        changeSavedState: (Map<String, List<Any?>>) -> Map<String, List<Any?>> = { it },
    ) {
        val savedState = runOnIdle { checkNotNull(process).saveState() }
        endProcess()
        waitForIdle()
        process = NavTestProcess(modules, changeSavedState(savedState))
        waitForIdle()
    }

    private fun endProcess() {
        val endedProcess = process
        process = null
        endedProcess?.end()
    }

    @Composable
    private fun Navigation(appNavController: AppNavController) =
        if (showsBars) AppNavigationSuite(appNavController) { MainNavHost(appNavController) } else MainNavHost(appNavController)

    @Composable
    private fun Content(process: NavTestProcess) = KoinIsolatedContext(process.koin) {
        CompositionLocalProvider(
            LocalLifecycleOwner provides process,
            LocalViewModelStoreOwner provides process,
            LocalSavedStateRegistryOwner provides process,
            LocalSaveableStateRegistry provides process.saveableStateRegistry,
        ) {
            val appNavController = rememberAppNavController()
            controller = appNavController
            AppTheme {
                SharedTransitionLayout {
                    val appState = remember(this) { AppState(sharedTransitionScope = this) }
                    CompositionLocalProvider(LocalAppState provides appState) { Navigation(appNavController) }
                }
            }
        }
    }
}
