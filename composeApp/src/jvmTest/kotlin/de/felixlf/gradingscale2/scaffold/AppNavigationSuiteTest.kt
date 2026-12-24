package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.navigation.AppNavControllerImpl
import de.felixlf.gradingscale2.navigation.AppNavState
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalContentWidth
import de.felixlf.gradingscale2.uicomponents.adaptive.currentContentWidth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class AppNavigationSuiteTest {
    private var windowSize by mutableStateOf(IntSize(1280, 800))
    private val windowInfo = object : WindowInfo {
        override val isWindowFocused = true
        override val containerSize get() = windowSize
    }
    private val controller = AppNavControllerImpl(AppNavState.Start)
    private var localWidth: Dp = Dp.Unspecified
    private var contentWidth: Dp = Dp.Unspecified
    private var createdContents = 0

    @Test
    fun `The rail leaves exactly the width it announces`() = runSuite {
        listOf(920 to 840.dp, 1280 to 1200.dp).forEach { (window, content) ->
            resizeTo(window, 800)
            onNodeWithTag(CONTENT).assertLeftPositionInRootIsEqualTo(80.dp).assertWidthIsEqualTo(content)
            assertEquals(content, contentWidth)
        }
        resizeTo(640, 360)
        onNodeWithTag(CONTENT).assertLeftPositionInRootIsEqualTo(60.dp).assertWidthIsEqualTo(580.dp)
        assertEquals(580.dp, contentWidth)
    }

    /** Else a list would lay itself out for room that the second rail takes. */
    @Test
    fun `Two rails leave exactly the width they announce, also between side insets`() = LayoutDirection.entries.forEach { layoutDirection ->
        listOf(PlatformInsets.Zero to 520.dp, PlatformInsets(left = 30, right = 48) to 442.dp).forEach { (insets, content) ->
            controller.selectTab(Destinations.RubricsAndClasses)
            runSuite(sideInsets = insets, layoutDirection = layoutDirection) {
                resizeTo(640, 360)
                onNodeWithTag(CONTENT).assertWidthIsEqualTo(content)
                assertEquals(content, contentWidth)
                if (insets == PlatformInsets.Zero && layoutDirection == LayoutDirection.Ltr) {
                    onNodeWithTag(CONTENT).assertLeftPositionInRootIsEqualTo(120.dp)
                }

                controller.selectTab(Destinations.GradeScaleCalculator)
                waitForIdle()
                assertEquals(content + 60.dp, contentWidth)
                controller.selectTab(Destinations.RubricsAndClasses)
            }
        }
    }

    @Test
    fun `Split screen has one rail of 60 dp also with the parts`() = runSuite {
        controller.selectTab(Destinations.RubricsAndClasses)
        resizeTo(360, 400)
        onNodeWithTag(CONTENT).assertLeftPositionInRootIsEqualTo(60.dp).assertWidthIsEqualTo(300.dp)
        assertEquals(300.dp, contentWidth)
    }

    @Test
    fun `The bars take 104 dp with the parts and 80 dp without`() = listOf(0, 48).forEach { systemBar ->
        listOf(1f, 2f).forEach { fontScale ->
            runSuite(fontScale = fontScale, sideInsets = PlatformInsets(bottom = systemBar)) {
                resizeTo(320, 640)
                controller.selectTab(Destinations.GradeScaleCalculator)
                waitForIdle()
                // One bar with a label, which may grow with the text.
                if (fontScale == 1f) onNodeWithTag(CONTENT).assertHeightIsEqualTo((640 - 80 - systemBar).dp)

                controller.selectTab(Destinations.RubricsAndClasses)
                waitForIdle()
                onNodeWithTag(CONTENT).assertHeightIsEqualTo((640 - 104 - systemBar).dp)
            }
        }
    }

    /** Bars above the keyboard would take 104 dp from the field that is typed in. */
    @Test
    fun `The open keyboard covers both bars`() = runSuite(sideInsets = PlatformInsets(bottom = 48), keyboardHeight = 300) {
        listOf(Destinations.GradeScaleCalculator, Destinations.RubricsAndClasses).forEach { tab ->
            controller.selectTab(tab)
            resizeTo(360, 640)
            onNodeWithTag(CONTENT).assertHeightIsEqualTo(340.dp)
        }
    }

    @Test
    fun `The rail does not grow with the text`() = runSuite(fontScale = 2f) {
        onNodeWithTag(CONTENT).assertLeftPositionInRootIsEqualTo(80.dp).assertWidthIsEqualTo(1200.dp)
    }

    @Test
    fun `Without a rail the content has the window`() = runSuite {
        resizeTo(599, 800)
        assertEquals(Dp.Unspecified, localWidth)
        assertEquals(599.dp, contentWidth)

        resizeTo(1280, 800)
        openWizard()
        waitForIdle()
        onNodeWithTag(CONTENT).assertLeftPositionInRootIsEqualTo(0.dp).assertWidthIsEqualTo(1280.dp)
        assertEquals(1280.dp, contentWidth)
    }

    @Test
    fun `Resizing through all layouts never creates the content again`() = runSuite {
        listOf(1280 to 800, 1280 to 560, 640 to 360, 400 to 800, 700 to 900).forEach { (width, height) ->
            resizeTo(width, height)
            onNodeWithTag(CONTENT).assertIsDisplayed()
            Destinations.entries.forEach { tab ->
                controller.selectTab(tab)
                waitForIdle()
            }
        }
        openWizard()
        waitForIdle()

        assertEquals(1, createdContents)
    }

    @Test
    fun `Labels show from 640 dp height, below it the icons say the name`() = runSuite {
        resizeTo(1280, 640)
        onNodeWithText(IMPORTER).assertIsDisplayed()

        resizeTo(1280, 639)
        onNodeWithText(IMPORTER).assertDoesNotExist()
        onNode(isSelectable() and hasContentDescription(IMPORTER)).assertIsDisplayed()
    }

    @Test
    fun `All tabs fit without scrolling at every size and at 200 percent text`() = runSuite(fontScale = 2f) {
        listOf(1280 to 640, 1280 to 480, 640 to 312).forEach { (width, height) ->
            resizeTo(width, height)
            val tabs = onAllNodes(isSelectable())
            assertEquals(Destinations.entries.size, tabs.fetchSemanticsNodes().size)
            Destinations.entries.indices.forEach { index -> tabs[index].assertIsDisplayed().assertHeightIsAtLeast(48.dp) }
        }
    }

    @Test
    fun `All tabs and parts fit without scrolling at every size and at 200 percent text`() = runSuite(fontScale = 2f) {
        controller.selectTab(Destinations.RubricsAndClasses)
        listOf(1280 to 640, 1280 to 480, 640 to 312).forEach { (width, height) ->
            resizeTo(width, height)
            RubricPart.entries.forEach { part ->
                controller.selectPart(part)
                waitForIdle()
                val tabs = onAllNodes(isSelectable())
                assertEquals(Destinations.entries.size + RubricPart.entries.size, tabs.fetchSemanticsNodes().size)
                tabs.fetchSemanticsNodes().indices.forEach { index ->
                    val bounds = tabs[index].assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot()
                    assertTrue(bounds.top >= 0.dp && bounds.bottom <= height.dp, "$width x $height, $part, tab $index: $bounds")
                }
            }
        }
    }

    @Test
    fun `In a very low window the selected tab is scrolled into view`() = runSuite {
        resizeTo(640, 150)
        onNode(isSelectable() and hasContentDescription(IMPORTER)).assertIsNotDisplayed()

        controller.selectTab(Destinations.GradeImporter)
        waitForIdle()

        onNode(isSelectable() and hasContentDescription(IMPORTER)).assertIsDisplayed().assertIsSelected()
    }

    @Test
    fun `A tap on a tab opens it`() = runSuite {
        onNode(isSelectable() and hasText(IMPORTER)).performClick().assertIsSelected()

        assertEquals(AppNavState.Start.copy(tab = Destinations.GradeImporter), controller.state)
    }

    /** Any route above the list of a part: the bars are hidden there. */
    private fun openWizard() {
        controller.selectTab(Destinations.RubricsAndClasses)
        controller.open(CreateRubricRoute)
    }

    @Test
    fun `Hovering an icon shows its name`() = runSuite {
        resizeTo(1280, 560)
        onNodeWithText(RUBRICS).assertDoesNotExist()

        mainClock.autoAdvance = false
        onNode(isSelectable() and hasContentDescription(RUBRICS)).performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(600)

        onNodeWithText(RUBRICS).assertIsDisplayed()
    }

    @Test
    fun `The announced width is the measured one between side insets`() = LayoutDirection.entries.forEach { layoutDirection ->
        runSuite(sideInsets = PlatformInsets(left = 30, right = 48), layoutDirection = layoutDirection) {
            resizeTo(1000, 800)

            onNodeWithTag(CONTENT).assertWidthIsEqualTo(842.dp)
            assertEquals(842.dp, contentWidth)
        }
    }

    private fun ComposeUiTest.resizeTo(width: Int, height: Int) {
        windowSize = IntSize(width, height)
        waitForIdle()
    }

    private fun runSuite(
        fontScale: Float = 1f,
        sideInsets: PlatformInsets = PlatformInsets.Zero,
        keyboardHeight: Int = 0,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = 1280, height = 900) {
        val windowInsets = object : PlatformWindowInsets {
            override val systemBars = sideInsets
        }
        setContent {
            CompositionLocalProvider(
                LocalWindowInfo provides windowInfo,
                LocalDensity provides Density(1f, fontScale),
                LocalPlatformWindowInsets provides windowInsets,
                LocalLayoutDirection provides layoutDirection,
            ) {
                AppTheme {
                    AppNavigationSuite(
                        appNavController = controller,
                        modifier = Modifier.testKeyboard(keyboardHeight).requiredSize(windowSize.width.dp, windowSize.height.dp),
                    ) {
                        remember { createdContents++ }
                        localWidth = LocalContentWidth.current
                        contentWidth = currentContentWidth()
                        // Pads like PersistentScaffold: only for insets that the navigation has not consumed.
                        Box(Modifier.windowInsetsPadding(ScaffoldDefaults.contentWindowInsets)) {
                            Box(Modifier.fillMaxSize().testTag(CONTENT)) { Text("content") }
                        }
                    }
                }
            }
        }
        waitForIdle()
        block()
    }

    private companion object {
        const val CONTENT = "content"
        const val RUBRICS = "Rubrics & Classes"
        const val IMPORTER = "Grade Importer"
    }
}
