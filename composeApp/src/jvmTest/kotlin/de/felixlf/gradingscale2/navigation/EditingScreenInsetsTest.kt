package de.felixlf.gradingscale2.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.AppState
import de.felixlf.gradingscale2.LocalAppState
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.EditClassWindowEntry
import de.felixlf.gradingscale2.feature.classes.api.NewClassWindowEntry
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationScreenEntry
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SCREEN = "screen"
private const val MESSAGE = "Couldn't save"
private const val WIDTH = 500
private const val HEIGHT = 400

/**
 * The coloured title of wizard, editor and class must reach the status bar and the sides, so the navigation may only
 * keep the bottom free for them. All other screens get every inset.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class, ExperimentalSharedTransitionApi::class)
class EditingScreenInsetsTest {
    private val snackbarHostState = SnackbarHostState()

    /** A phone on its side with three buttons on the left. Different numbers, so no side can stand in for another. */
    private val insets = object : PlatformWindowInsets {
        override val systemBars: PlatformInsets = PlatformInsets(left = 48, top = 24, right = 20, bottom = 16)
    }

    private val fakeScreens = module {
        single { snackbarHostState }
        single { CreateRubricScreenEntry { modifier, _, _ -> Screen(modifier) } }
        single { EditRubricScreenEntry { _, modifier, _, _, _, _ -> Screen(modifier) } }
        single { ClassScreenEntry { _, modifier, _, _, _ -> Screen(modifier) } }
        single { EvaluationScreenEntry { _, modifier, _, _, _ -> Screen(modifier) } }
        single { EditClassWindowEntry { _, _ -> } }
        single { NewClassWindowEntry { _, _ -> } }
    }

    @Test
    fun `The wizard gets the whole window but the bottom`() = runRoute(CreateRubricRoute) { assertEquals(editingBounds, screenBounds()) }

    @Test
    fun `The editor gets the whole window but the bottom`() = runRoute(EditRubricRoute("r")) { assertEquals(editingBounds, screenBounds()) }

    @Test
    fun `The class gets the whole window but the bottom`() = runRoute(ClassRoute("c")) { assertEquals(editingBounds, screenBounds()) }

    @Test
    fun `An evaluation stays clear of all system bars`() =
        runRoute(EvaluationRoute("e")) { assertEquals(DpRect(48.dp, 24.dp, 480.dp, 384.dp), screenBounds()) }

    @Test
    fun `The wizard's snackbar stays clear of the bars at the side`() = runRoute(CreateRubricRoute, message = MESSAGE) {
        val bounds = onNodeWithText(MESSAGE).getUnclippedBoundsInRoot()
        // The bar has 12 dp around it and 16 dp before its text.
        assertTrue(bounds.left >= (48 + 12 + 16).dp, "The text starts at ${bounds.left}")
    }

    private val editingBounds = DpRect(0.dp, 0.dp, WIDTH.dp, (HEIGHT - 16).dp)

    private fun ComposeUiTest.screenBounds(): DpRect = onNodeWithTag(SCREEN).getUnclippedBoundsInRoot()

    @Composable
    private fun Screen(modifier: Modifier) = Box(modifier.fillMaxSize().testTag(SCREEN))

    @Composable
    private fun App(route: NavKey) = SharedTransitionLayout {
        val appState = remember(this) { AppState(sharedTransitionScope = this) }
        CompositionLocalProvider(LocalAppState provides appState) {
            MainNavHost(appNavController = remember { AppNavControllerImpl(stateWith(route)) })
        }
    }

    private fun stateWith(route: NavKey) = checkNotNull(partOf(route)).let { part ->
        AppNavState.Start.copy(tab = Destinations.RubricsAndClasses, part = part).withStack(part, persistentListOf(route))
    }

    private fun runRoute(route: NavKey, message: String? = null, check: ComposeUiTest.() -> Unit) {
        // loadModules, not modules(): the compiler plugin would ask for fakes of the whole app.
        val koin = koinApplication().apply { koin.loadModules(listOf(fakeScreens)) }
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                KoinIsolatedContext(koin) {
                    CompositionLocalProvider(LocalPlatformWindowInsets provides insets) {
                        AppTheme {
                            App(route)
                            LaunchedEffect(message) { message?.let { snackbarHostState.showSnackbar(it) } }
                        }
                    }
                }
            }
            mainClock.advanceTimeBy(500)
            check()
        }
        koin.close()
    }
}
