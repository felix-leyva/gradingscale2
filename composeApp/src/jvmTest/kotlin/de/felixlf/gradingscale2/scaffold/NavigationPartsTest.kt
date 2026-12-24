package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The parts of "Rubrics & Classes" in bar and rail: which one is lit, what it says and what a tap does. */
@OptIn(ExperimentalTestApi::class)
class NavigationPartsTest {
    private var selectedTab by mutableStateOf(Destinations.Rubrics)
    private var selectedPart by mutableStateOf(NavigationPart.Evaluations)
    private var isEditing by mutableStateOf(false)
    private var testColors: PartsNavigationColors? = null
    private var surfaceContainerHighest = Color.Unspecified

    @Test
    fun `Exactly the lit part is selected and a tap lights another one`() = listOf<Pair<Pair<Int, Int>, @Composable () -> Unit>>(
        (320 to 640) to { SecondBar() },
        (1280 to 800) to { RailWithParts(NavigationLayout.LabelRail) },
        (1280 to 560) to { RailWithParts(NavigationLayout.IconRail) },
        (640 to 360) to { SideRails() },
    ).forEach { (window, content) ->
        selectedPart = NavigationPart.Evaluations
        runNavigation(window.first, window.second, content = content) {
            NavigationPart.entries.reversed().forEach { tapped ->
                part(tapped).performClick()
                waitForIdle()

                assertEquals(tapped, selectedPart)
                NavigationPart.entries.forEach { part ->
                    part(part).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
                    if (part == tapped) part(part).assertIsSelected() else part(part).assertIsNotSelected()
                }
            }
            assertEquals(Destinations.Rubrics, selectedTab)
        }
    }

    @Test
    fun `The second bar shows icons beside the words, but not at large text`() {
        var iconOffset = 0f
        fun ComposeUiTest.measureIconOffset() {
            val word = onNodeWithText("Classes", useUnmergedTree = true).getUnclippedBoundsInRoot()
            val item = part(NavigationPart.Classes).getUnclippedBoundsInRoot()
            iconOffset = ((word.left + word.right) / 2 - (item.left + item.right) / 2).value
        }
        listOf(320 to 1f, 360 to 1f, 411 to 1.3f).forEach { (width, fontScale) ->
            runNavigation(width, 640, fontScale, { SecondBar() }) { measureIconOffset() }
            assertTrue(abs(iconOffset - 12f) <= 1f, "icon at $width dp, $fontScale: $iconOffset")
        }
        listOf(320 to 1.5f, 360 to 2f, 599 to 1.5f).forEach { (width, fontScale) ->
            runNavigation(width, 640, fontScale, { SecondBar() }) { measureIconOffset() }
            assertTrue(abs(iconOffset) <= 1f, "no icon at $width dp, $fontScale: $iconOffset")
        }
    }

    @Test
    fun `The main bar without labels still says every name and lights one tab`() = runNavigation(320, 640, content = { MainBar() }) {
        assertEquals(Destinations.entries.size, onAllNodes(isSelectable()).fetchSemanticsNodes().size)
        TAB_NAMES.forEach { name ->
            onNodeWithText(name).assertDoesNotExist()
            tab(name).assertHeightIsAtLeast(56.dp)
        }
        tab("Rubrics").assertIsSelected()

        tab("Grade Importer").performClick().assertIsSelected()

        assertEquals(Destinations.GradeImporter, selectedTab)
        tab("Rubrics").assertIsNotSelected()
    }

    @Test
    fun `Hovering an icon of the main bar shows its name`() = runNavigation(320, 640, content = { MainBar() }) {
        mainClock.autoAdvance = false
        tab("Calculator").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(600)

        onNodeWithText("Calculator").assertIsDisplayed()
    }

    @Test
    fun `In the rail the parts stand between the lit item and the next one`() = listOf(
        NavigationLayout.LabelRail to 800,
        NavigationLayout.IconRail to 560,
    ).forEach { (layout, height) ->
        runNavigation(1280, height, content = { RailWithParts(layout) }) {
            val group = onNodeWithTag(PARTS).getUnclippedBoundsInRoot()
            val tabs = onAllNodes(isSelectable() and !hasAnyAncestor(hasTestTag(PARTS)))
            val lit = tabs[Destinations.Rubrics.ordinal].assertIsSelected().getUnclippedBoundsInRoot()
            val next = tabs[Destinations.Rubrics.ordinal + 1].getUnclippedBoundsInRoot()

            assertTrue(lit.bottom <= group.top && group.bottom <= next.top, "$lit $group $next")
            assertTrue(group.width <= 79.dp, "wider than the rail: ${group.width}")

            selectedTab = Destinations.GradeScaleList
            waitForIdle()
            onNodeWithTag(PARTS).assertDoesNotExist()
            selectedTab = Destinations.Rubrics
        }
    }

    /** The longest word fits the 80 dp rail only closely; without a size that fits, the labels would be missing. */
    @Test
    fun `The parts in the rail show their labels at every text size`() = listOf(1f, 1.3f, 2f).forEach { fontScale ->
        runNavigation(1280, 800, fontScale, { RailWithParts(NavigationLayout.LabelRail) }) {
            listOf("Evaluations", "Rubrics", "Classes").forEach { word ->
                val label = onNode(hasText(word) and hasAnyAncestor(hasTestTag(PARTS)), useUnmergedTree = true)
                assertTrue(label.assertIsDisplayed().getUnclippedBoundsInRoot().height < 25.dp, "$word is broken at $fontScale")
            }
        }
    }

    /** A rail without labels is for a window that is too low for them; the names stay for screen readers and the tooltip. */
    @Test
    fun `In a rail without labels the parts are icons that still say their name`() =
        runNavigation(1280, 560, content = { RailWithParts(NavigationLayout.IconRail) }) {
            NavigationPart.entries.forEach { part ->
                onNodeWithText(part.name, useUnmergedTree = true).assertDoesNotExist()
                part(part).assert(hasContentDescription(part.name))
            }
        }

    /** The lit label stands below its light pill, on the dark container: the pill's own text colour cannot be read there. */
    @Test
    fun `The lit label in the rail is as light as the others while editing`() {
        isEditing = true
        runNavigation(1280, 800, content = { RailWithParts(NavigationLayout.LabelRail) }) {
            val colors = NavigationPart.entries.map { part ->
                val results = mutableListOf<TextLayoutResult>()
                onNode(hasText(part.name) and hasAnyAncestor(hasTestTag(PARTS)), useUnmergedTree = true)
                    .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
                results.single().layoutInput.style.color
            }
            assertEquals(listOf(Color.White, Color.White, Color.White), colors)
        }
    }

    /** 312 dp do not hold the group and what stands above it. */
    @Test
    fun `A low rail scrolls the lit item and all its parts into view`() {
        selectedTab = Destinations.Classes
        runNavigation(1280, 312, content = { RailWithParts(NavigationLayout.IconRail) }) {
            tab("Grades List").assertIsNotDisplayedAtAll()
            NavigationPart.entries.forEach { part -> part(part).assertIsFullyDisplayed(windowHeight = 312) }

            selectedTab = Destinations.GradeScaleList
            waitForIdle()
            tab("Grades List").assertIsFullyDisplayed(windowHeight = 312)
        }
    }

    @Test
    fun `The side rails keep a touch target of 48 dp and scroll in a very low window`() {
        runNavigation(640, 312, fontScale = 2f, content = { SideRails() }) {
            assertEquals(Destinations.entries.size + NavigationPart.entries.size, onAllNodes(isSelectable()).fetchSemanticsNodes().size)
            NavigationPart.entries.forEach { part(it).assertHeightIsAtLeast(48.dp).assertIsFullyDisplayed(windowHeight = 312) }
        }
        selectedPart = NavigationPart.Classes
        runNavigation(640, 100, content = { SideRails() }) {
            part(NavigationPart.Classes).assertIsFullyDisplayed(windowHeight = 100)
        }
    }

    @Test
    fun `Only the parts take the editing colour`() = listOf<Pair<Pair<Int, Int>, @Composable () -> Unit>>(
        (320 to 640) to { BothBars() },
        (1280 to 800) to { RailWithParts(NavigationLayout.LabelRail) },
        (640 to 360) to { SideRails() },
    ).forEach { (window, content) ->
        isEditing = false
        runNavigation(window.first, window.second, content = content) {
            val neutralMain = mainTab().edgeColor()
            NavigationPart.entries.forEach { assertNotEquals(EDITING_CONTAINER, part(it).edgeColor(), "$window $it") }

            isEditing = true
            waitForIdle()

            NavigationPart.entries.forEach { assertEquals(EDITING_CONTAINER, part(it).edgeColor(), "$window $it") }
            assertEquals(neutralMain, mainTab().edgeColor(), "$window main")
        }
    }

    @Test
    fun `The neutral parts stand out from the rail around them`() = runNavigation(
        width = 1280,
        height = 800,
        content = { RailWithParts(NavigationLayout.LabelRail) },
    ) {
        val background = NavigationPart.entries.map { part(it).edgeColor() }.distinct().single()

        assertEquals(surfaceContainerHighest, background)
    }

    @Test
    fun `Only the lit part has a pill and the colour that belongs on it`() {
        testColors = PartsNavigationColors(container = Color.White, items = SIGNAL_COLORS)
        listOf<Pair<Pair<Int, Int>, @Composable () -> Unit>>(
            (360 to 640) to { SecondBar() },
            (1280 to 800) to { RailWithParts(NavigationLayout.LabelRail) },
            (640 to 360) to { SideRails() },
        ).forEach { (window, content) ->
            runNavigation(window.first, window.second, content = content, pixelsPerDp = 2f) {
                NavigationPart.entries.forEach { lit ->
                    selectedPart = lit
                    waitForIdle()
                    NavigationPart.entries.forEach { assertSignalColors(part(it), isLit = it == lit, name = "$window: $it, lit $lit") }
                }
            }
        }
    }

    @Test
    fun `Only the lit icon of the main bar has a pill and the colour that belongs on it`() =
        runNavigation(360, 640, content = { MainBar(SIGNAL_COLORS) }, pixelsPerDp = 2f) {
            Destinations.entries.forEach { lit ->
                selectedTab = lit
                waitForIdle()
                val tabs = onAllNodes(isSelectable())
                Destinations.entries.forEach { assertSignalColors(tabs[it.ordinal], isLit = it == lit, name = "$it, lit $lit") }
            }
        }

    /** For screen readers: "tab 1 of 3" for the parts, counted apart from the main tabs, also inside the rail. */
    @Test
    fun `The parts and the main tabs are a group of tabs each`() = listOf<Pair<Pair<Int, Int>, @Composable () -> Unit>>(
        (320 to 640) to { BothBars() },
        (1280 to 800) to { RailWithParts(NavigationLayout.LabelRail) },
        (640 to 360) to { SideRails() },
    ).forEach { (window, content) ->
        runNavigation(window.first, window.second, content = content) {
            val tabsPerGroup = onAllNodes(isSelectable(), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .groupingBy { tab -> tab.nearestTabGroup()?.id }
                .eachCount()
            assertEquals(listOf(NavigationPart.entries.size, Destinations.entries.size), tabsPerGroup.values.sorted(), "$window")
            assertTrue(null !in tabsPerGroup, "$window: a tab without a group")
        }
    }

    private fun assertSignalColors(item: SemanticsNodeInteraction, isLit: Boolean, name: String) {
        val pixels = item.captureToImage().toPixelMap()
        val colors = buildSet { for (x in 0 until pixels.width) for (y in 0 until pixels.height) add(pixels[x, y]) }
        assertEquals(isLit, SIGNAL_COLORS.indicator in colors, "pill of $name")
        assertEquals(isLit, SIGNAL_COLORS.selected in colors, "lit colour of $name")
        assertEquals(!isLit, SIGNAL_COLORS.unselected in colors, "unlit colour of $name")
    }

    private fun SemanticsNode.nearestTabGroup(): SemanticsNode? =
        generateSequence(parent) { it.parent }.firstOrNull { SemanticsProperties.SelectableGroup in it.config }

    private fun SemanticsNodeInteraction.edgeColor(): Color = captureToImage().toPixelMap().run { this[0, height / 2] }

    private fun ComposeUiTest.mainTab(): SemanticsNodeInteraction =
        onNode(isSelectable() and (hasText("Calculator") or hasContentDescription("Calculator")))

    /** Counted from "Evaluations", because until part 9a "Rubrics" and "Classes" are also names of main tabs. */
    private fun ComposeUiTest.part(part: NavigationPart): SemanticsNodeInteraction {
        val tabs = onAllNodes(isSelectable())
        val evaluations = hasText("Evaluations") or hasContentDescription("Evaluations")
        return tabs[tabs.fetchSemanticsNodes().indexOfFirst(evaluations::matches) + part.ordinal]
    }

    private fun ComposeUiTest.tab(name: String): SemanticsNodeInteraction = onNode(isSelectable() and hasContentDescription(name))

    private fun SemanticsNodeInteraction.assertIsFullyDisplayed(windowHeight: Int) {
        val bounds = getUnclippedBoundsInRoot()
        assertTrue(bounds.top >= 0.dp && bounds.bottom <= windowHeight.dp && bounds.height > 0.dp, "not in view: $bounds")
    }

    private fun SemanticsNodeInteraction.assertIsNotDisplayedAtAll() {
        assertTrue(getUnclippedBoundsInRoot().bottom <= 0.dp)
    }

    @Composable
    private fun SecondBar() = PartsBar(selected = selectedPart, onSelect = { selectedPart = it }, colors = partsColors())

    @Composable
    private fun MainBar(colors: CompactNavigationBarColors = compactNavigationBarColors()) = IconNavigationBar(
        selected = selectedTab,
        onSelect = { selectedTab = it },
        containerColor = Color.White,
        colors = colors,
    )

    @Composable
    private fun BothBars() = Column {
        SecondBar()
        MainBar()
    }

    @Composable
    private fun RailWithParts(layout: NavigationLayout) = AppNavigationRail(
        layout = layout,
        selected = selectedTab,
        onSelect = { selectedTab = it },
        containerColor = Color.White,
        colors = compactNavigationBarColors(),
        belowSelected = {
            if (selectedTab == Destinations.Rubrics || selectedTab == Destinations.Classes) {
                RailPartsGroup(
                    layout = layout,
                    selected = selectedPart,
                    onSelect = { selectedPart = it },
                    colors = partsColors(neutral = neutralRailPartsColors()),
                    modifier = Modifier.testTag(PARTS),
                )
            }
        },
    )

    @Composable
    private fun SideRails() = PhoneSideRails(
        selected = selectedTab,
        onSelect = { selectedTab = it },
        containerColor = Color.White,
        colors = compactNavigationBarColors(),
        selectedPart = selectedPart,
        onSelectPart = { selectedPart = it },
        partsColors = partsColors(),
    )

    @Composable
    private fun partsColors(neutral: PartsNavigationColors = neutralPartsColors()): PartsNavigationColors =
        testColors ?: if (isEditing) editingPartsColors() else neutral

    /** [width] and [height] in dp. */
    private fun runNavigation(
        width: Int,
        height: Int,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
        pixelsPerDp: Float = 1f,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = (width * pixelsPerDp).toInt(), height = (height * pixelsPerDp).toInt()) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(pixelsPerDp, fontScale)) {
                AppTheme {
                    surfaceContainerHighest = MaterialTheme.colorScheme.surfaceContainerHighest
                    Box(Modifier.requiredSize(width.dp, height.dp)) { content() }
                }
            }
        }
        waitForIdle()
        block()
    }

    private companion object {
        const val PARTS = "parts"
        val EDITING_CONTAINER = Color(0xFF006A60)

        /** Pure colours, so that each pixel says what it belongs to. */
        val SIGNAL_COLORS = CompactNavigationBarColors(
            selected = Color.Red,
            indicator = Color.Blue,
            unselected = Color.Green,
            selectedLabel = Color.Magenta,
        )
        val TAB_NAMES = listOf("Grades List", "Calculator", "Weighted Calculator", "Rubrics", "Classes", "Grade Importer")
    }
}
