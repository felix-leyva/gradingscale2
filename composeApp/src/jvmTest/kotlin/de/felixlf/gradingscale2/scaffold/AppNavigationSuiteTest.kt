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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.navigation.AppNavControllerImpl
import de.felixlf.gradingscale2.navigation.AppNavState
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalContentWidth
import de.felixlf.gradingscale2.uicomponents.adaptive.currentContentWidth
import java.util.Locale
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
    private var settingsOpened = 0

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

    /** Above the settings, which stand at the bottom of the rail. */
    @Test
    fun `All tabs fit without scrolling at every size and at 200 percent text`() = inEveryLanguage { language ->
        listOf(1f, 2f).forEach { fontScale ->
            runSuite(fontScale) {
                listOf(1280 to 640, 1280 to 480, 640 to 312).forEach { (width, height) ->
                    resizeTo(width, height)
                    assertAllFitAboveTheGear(Destinations.entries.size, "$width x $height at $fontScale, $language", language)
                }
            }
        }
    }

    /** Not where the labels of all of them are largest: how high those are depends on the font of the device, see below. */
    @Test
    fun `All tabs and parts fit without scrolling`() = inEveryLanguage { language ->
        listOf(1f to (1280 to 640), 1f to (1280 to 480), 2f to (1280 to 480)).forEach { (fontScale, size) ->
            runSuite(fontScale) {
                controller.selectTab(Destinations.RubricsAndClasses)
                resizeTo(size.first, size.second)
                RubricPart.entries.forEach { part ->
                    controller.selectPart(part)
                    waitForIdle()
                    val count = Destinations.entries.size + RubricPart.entries.size
                    assertAllFitAboveTheGear(count, "$size at $fontScale, $part, $language", language)
                }
            }
        }
    }

    /** The parts have a rail of their own here, which holds no settings. */
    @Test
    fun `On a phone on its side the tabs fit above the gear, and the parts beside them`() = runSuite(fontScale = 2f) {
        controller.selectTab(Destinations.RubricsAndClasses)
        resizeTo(640, 312)

        val gear = gear().assertLeftPositionInRootIsEqualTo(0.dp).getUnclippedBoundsInRoot()
        val (tabs, parts) = tabBounds().partition { it.left < gear.right }
        assertEquals(listOf(Destinations.entries.size, RubricPart.entries.size), listOf(tabs.size, parts.size))
        assertTrue(tabs.all { it.top >= 0.dp && it.bottom <= gear.top }, "$tabs, $gear")
        assertTrue(parts.all { it.top >= 0.dp && it.bottom <= 312.dp }, "$parts")
    }

    @Test
    fun `With the largest labels the lit tab and part are in sight, and all others by scrolling`() = runSuite(fontScale = 2f) {
        controller.selectTab(Destinations.RubricsAndClasses)
        resizeTo(1280, 640)
        RubricPart.entries.forEach { part ->
            controller.selectPart(part)
            waitForIdle()
            val gear = gear().assertIsDisplayed().getUnclippedBoundsInRoot()
            val lit = onAllNodes(isSelected())
            lit.fetchSemanticsNodes().indices.map { lit[it].getUnclippedBoundsInRoot() }.forEach { bounds ->
                assertTrue(bounds.top >= 0.dp && bounds.bottom <= gear.top, "$part: $bounds, $gear")
            }
        }
        onAllNodes(isSelectable()).fetchSemanticsNodes().indices.forEach { index ->
            onAllNodes(isSelectable())[index].performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `The gear is a button and no tab, and opens the settings`() = runSuite {
        listOf(1280 to 800, 1280 to 480, 640 to 312).forEachIndexed { index, (width, height) ->
            resizeTo(width, height)
            gear().assert(!isSelectable()).assertHeightIsAtLeast(48.dp).assertIsDisplayed().performClick()
            assertEquals(index + 1, settingsOpened)
        }
        assertEquals(AppNavState.Start, controller.state)
    }

    @Test
    fun `The gear shows its whole name in every language`() = inEveryLanguage { language ->
        listOf(1f, 1.3f, 2f).forEach { fontScale ->
            runSuite(fontScale) {
                val case = "$language at $fontScale"
                val results = mutableListOf<TextLayoutResult>()
                onNodeWithText(settingsNames.getValue(language)).assertIsDisplayed()
                    .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
                val label = results.single()
                assertEquals(1, label.lineCount, case)
                val width = label.getLineRight(0) - label.getLineLeft(0)
                assertTrue(width <= 79f, "$case: $width")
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

    private fun inEveryLanguage(block: (language: String) -> Unit) {
        val before = Locale.getDefault()
        try {
            settingsNames.keys.forEach { language ->
                Locale.setDefault(Locale.forLanguageTag(language))
                block(language)
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    private fun ComposeUiTest.assertAllFitAboveTheGear(count: Int, case: String, language: String) {
        val gear = gear(settingsNames.getValue(language)).assertIsDisplayed().getUnclippedBoundsInRoot()
        val tabs = tabBounds()
        assertEquals(count, tabs.size, case)
        tabs.forEach { tab ->
            assertTrue(tab.height >= 48.dp && tab.top >= 0.dp && tab.bottom <= gear.top, "$case: tab $tab, gear $gear")
        }
    }

    private fun ComposeUiTest.gear(name: String = settingsNames.getValue("en")) =
        onNode(hasClickAction() and (hasText(name) or hasContentDescription(name)))

    private fun ComposeUiTest.tabBounds(): List<DpRect> {
        val tabs = onAllNodes(isSelectable())
        return tabs.fetchSemanticsNodes().indices.map { tabs[it].getUnclippedBoundsInRoot() }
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
                        modifier = Modifier.testKeyboard { keyboardHeight }.requiredSize(windowSize.width.dp, windowSize.height.dp),
                        onOpenSettings = { settingsOpened++ },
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
        const val IMPORTER = "Import"
        val settingsNames = mapOf("en" to "Settings", "es" to "Configuración", "de" to "Einstellungen")
    }
}
