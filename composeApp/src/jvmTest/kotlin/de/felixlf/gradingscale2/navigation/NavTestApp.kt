package de.felixlf.gradingscale2.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.savedstate.compose.LocalSavedStateRegistryOwner
import de.felixlf.gradingscale2.AppState
import de.felixlf.gradingscale2.LocalAppState
import de.felixlf.gradingscale2.scaffold.AppNavigationSuite
import de.felixlf.gradingscale2.scaffold.testKeyboard
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.core.module.Module

/** App() with the bars, the system's Back and Esc, in a window of any size. [systemBars] = what the phone itself covers. */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalTestApi::class,
    ExperimentalSharedTransitionApi::class,
    ExperimentalCoroutinesApi::class,
    InternalComposeUiApi::class,
)
internal class NavTestApp(private val modules: List<Module>, private val systemBars: TestSystemBars = TestSystemBars.None) {
    /** Null while no process runs. */
    private var process by mutableStateOf<NavTestProcess?>(NavTestProcess(modules))

    /** The clock of the UIModels. The one of the screens is the test's own. */
    private val scheduler = TestCoroutineScheduler()

    val systemKeys = TestSystemKeys()

    /** An open keyboard covers this much of the bottom, the system's bar included. */
    var keyboardHeight by mutableStateOf(0)

    private var windowSize by mutableStateOf(IntSize.Zero)

    /** Of the running process. */
    lateinit var controller: AppNavController
        private set

    fun run(widthDp: Int = 400, heightDp: Int = 900, fontScale: Float = 1f, block: ComposeUiTest.() -> Unit) {
        windowSize = IntSize(widthDp, heightDp)
        Dispatchers.setMain(UnconfinedTestDispatcher(scheduler))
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

    /** Lets time pass for the UIModels: the pause after typing, and the stop of what nobody looks at. */
    fun ComposeUiTest.letPass(millis: Long) {
        runOnIdle { scheduler.advanceTimeBy(millis) }
        waitForIdle()
    }

    /** Turning the phone: Android only gives the running activity another window, see configChanges in its manifest. */
    fun ComposeUiTest.resizeWindow(widthDp: Int, heightDp: Int) {
        runOnIdle {
            windowSize = IntSize(widthDp, heightDp)
            (this as SkikoComposeUiTest).scene.size = windowSize
        }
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
        val insets = object : PlatformWindowInsets {
            override val systemBars = this@NavTestApp.systemBars.run {
                PlatformInsets(
                    left = left,
                    top = top,
                    right = right,
                    bottom = bottom,
                )
            }
        }
        // The scene of a test keeps telling its first size.
        val windowInfo = object : WindowInfo by LocalWindowInfo.current {
            override val containerSize get() = windowSize
            override val containerDpSize get() = DpSize(windowSize.width.dp, windowSize.height.dp)
        }
        CompositionLocalProvider(
            LocalWindowInfo provides windowInfo,
            LocalLifecycleOwner provides process,
            LocalViewModelStoreOwner provides process,
            LocalSavedStateRegistryOwner provides process,
            LocalSaveableStateRegistry provides process.saveableStateRegistry,
            LocalNavigationEventDispatcherOwner provides systemKeys,
            LocalPlatformWindowInsets provides insets,
        ) {
            val appNavController = rememberAppNavController()
            controller = appNavController
            AppTheme {
                SharedTransitionLayout(modifier = Modifier.then(systemKeys.keyEvents).testKeyboard(keyboardHeight)) {
                    val appState = remember(this) { AppState(sharedTransitionScope = this) }
                    // Without ripples: each tap would otherwise draw their whole fading, which took a quarter of the time of these tests.
                    CompositionLocalProvider(LocalAppState provides appState, LocalRippleConfiguration provides null) {
                        AppNavigationSuite(appNavController) { MainNavHost(appNavController) }
                    }
                }
            }
        }
    }
}
