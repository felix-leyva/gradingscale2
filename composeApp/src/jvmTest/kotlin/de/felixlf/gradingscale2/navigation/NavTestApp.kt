package de.felixlf.gradingscale2.navigation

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
import arrow.core.Some
import de.felixlf.gradingscale2.AppShell
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.usecases.GetCalculationSettingsUseCase
import de.felixlf.gradingscale2.entities.usecases.GetChosenGradeStrategyUseCase
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.GetSeenCoachMarksUseCase
import de.felixlf.gradingscale2.entities.usecases.SetChosenGradePercentageUseCase
import de.felixlf.gradingscale2.entities.usecases.SetCoachMarksSeenUseCase
import de.felixlf.gradingscale2.entities.usecases.SetShownDecimalsUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.GetSyncWordUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import de.felixlf.gradingscale2.scaffold.testKeyboard
import de.felixlf.gradingscale2.synchost.SyncOff
import de.felixlf.gradingscale2.synchost.SyncSetupOff
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.utils.LocalDecimalSeparator
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.core.module.Module
import org.koin.dsl.module

/** App() with the bars, the system's Back and Esc, in a window of any size. [systemBars] = what the phone itself covers. */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalTestApi::class,
    ExperimentalCoroutinesApi::class,
    InternalComposeUiApi::class,
)
internal class NavTestApp(
    modules: List<Module>,
    private val systemBars: TestSystemBars = TestSystemBars.None,
    /** What App() reads from the device. */
    private val decimalSeparator: Char = '.',
) {
    /** What the device has stored, so it outlives a process. At first as on a new device. */
    private val calculationSettings = MutableStateFlow(CalculationSettings())

    /**
     * The release switch is off and nothing syncs, as in a release, unless a test brings its own. All help marks count as
     * seen, or they would cover the first screen of every test.
     */
    private val modules = listOf(
        module {
            single { AccountFeatures(isEnabled = false) }
            single<SyncService> { SyncOff }
            single { GetSeenCoachMarksUseCase { flowOf(CoachMarkScreen.entries.toImmutableSet()) } }
            single { SetCoachMarksSeenUseCase { Some(Unit) } }
            single<SyncSetup> { SyncSetupOff }
            // The calculators and the settings window look at the same.
            single { GetCalculationSettingsUseCase { calculationSettings } }
            single {
                SetChosenGradePercentageUseCase { option -> Some(calculationSettings.update { it.copy(chosenGrade = option) }) }
            }
            single { GetChosenGradeStrategyUseCase { calculationSettings.map(CalculationStrategies::chosenGrade) } }
            single {
                SetShownDecimalsUseCase { option -> Some(calculationSettings.update { it.copy(decimals = option) }) }
            }
            single { GetResultRoundingUseCase { calculationSettings.map(CalculationStrategies::resultRounding).distinctUntilChanged() } }
            // The rubric screens ask for it in every build; without sync it says nothing.
            single<GetSyncWordUseCase> { GetSyncWordUseCase { flowOf(SyncWord.Unsaid) } }
        },
    ) + modules

    /** Null while no process runs. */
    private var process by mutableStateOf<NavTestProcess?>(NavTestProcess(this.modules))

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

    /**
     * Turning the phone: Android only gives the running activity another window, see configChanges in its manifest.
     * Afterwards assertIsDisplayed still measures with the first size, so compare the bounds yourself.
     */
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
        val insets = remember { TestAppInsets(systemBars) { keyboardHeight } }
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
            LocalDecimalSeparator provides decimalSeparator,
        ) {
            val appNavController = rememberAppNavController()
            controller = appNavController
            AppTheme {
                // Without ripples: each tap would otherwise draw their whole fading, which took a quarter of the time of these tests.
                CompositionLocalProvider(LocalRippleConfiguration provides null) {
                    AppShell(appNavController, Modifier.then(systemKeys.keyEvents).testKeyboard { keyboardHeight })
                }
            }
        }
    }
}
