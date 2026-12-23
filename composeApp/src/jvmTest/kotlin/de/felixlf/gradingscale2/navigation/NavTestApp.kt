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
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.savedstate.compose.LocalSavedStateRegistryOwner
import de.felixlf.gradingscale2.AppState
import de.felixlf.gradingscale2.LocalAppState
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.core.module.Module

/** App() without the bars, so a test can also change the tab above a deeper screen, where the app hides the bars. */
@OptIn(ExperimentalTestApi::class, ExperimentalSharedTransitionApi::class, ExperimentalCoroutinesApi::class)
internal class NavTestApp(private val modules: List<Module>) {
    /** Null while no process runs. */
    private var process by mutableStateOf<NavTestProcess?>(NavTestProcess(modules))

    /** Of the running process. */
    lateinit var controller: AppNavController
        private set

    fun run(widthDp: Int = 400, block: ComposeUiTest.() -> Unit) {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            runDesktopComposeUiTest(width = widthDp, height = 900) {
                setContent { process?.let { Content(it) } }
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
                    CompositionLocalProvider(LocalAppState provides appState) { MainNavHost(appNavController) }
                }
            }
        }
    }
}
