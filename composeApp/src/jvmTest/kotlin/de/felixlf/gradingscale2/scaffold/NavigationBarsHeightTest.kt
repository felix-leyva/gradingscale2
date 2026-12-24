package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The room that grading has on a small phone is calculated with these sizes (#68 AC-4): two bars of 104 dp, two rails of
 * 120 dp, at every text size.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class NavigationBarsHeightTest {
    private var fontScale by mutableStateOf(1f)
    private var selectedPart by mutableStateOf(RubricPart.Evaluations)

    @Test
    fun `Both bars together are 104 dp high`() = runNavigation(width = 320, height = 640, content = { PhoneBars() }) {
        forEveryTextSizeAndPart {
            onNodeWithTag(NAVIGATION).assertHeightIsEqualTo(104.dp).assertWidthIsEqualTo(320.dp)
        }
    }

    @Test
    fun `The system bar comes on top of the 104 dp once`() = runNavigation(
        width = 320,
        height = 640,
        systemBars = PlatformInsets(top = 24, bottom = 48),
        content = { PhoneBars() },
    ) {
        onNodeWithTag(NAVIGATION).assertHeightIsEqualTo(152.dp)
    }

    /** A camera cutout or a navigation bar at the side: nothing to tap lies under it, and the words know the room left. */
    @Test
    fun `Both bars keep out of the insets at the sides`() = listOf(
        PlatformInsets(left = 48) to 48.dp..360.dp,
        PlatformInsets(right = 48) to 0.dp..312.dp,
    ).forEach { (insets, room) ->
        runNavigation(width = 360, height = 640, systemBars = insets, content = { PhoneBars() }) {
            forEveryTextSizeAndPart {
                val tabs = onAllNodes(isSelectable())
                assertEquals(RubricPart.entries.size + Destinations.entries.size, tabs.fetchSemanticsNodes().size)
                tabs.fetchSemanticsNodes().indices.forEach { index ->
                    val bounds = tabs[index].getUnclippedBoundsInRoot()
                    assertTrue(bounds.left >= room.start && bounds.right <= room.endInclusive, "tab $index: $bounds, room $room")
                }
                WORDS.forEach { word -> assertFalse(isCut(word), "$word at $fontScale, room $room") }
            }
        }
    }

    @Test
    fun `No word of the second bar is cut at 320 dp`() = runNavigation(width = 320, height = 640, content = { PhoneBars() }) {
        forEveryTextSizeAndPart {
            WORDS.forEach { word -> assertFalse(isCut(word), "$word at $fontScale") }
        }
    }

    /**
     * A real phone seldom has whole pixels per dp: every padding is then rounded on its own, and a word that just fits
     * gets some pixels less than the sum of the paddings says. Every pixel width, because only few widths show it.
     */
    @Test
    fun `No word of the second bar is cut where the paddings are rounded`() {
        val cutWords = mutableListOf<String>()
        listOf(
            Triple(1.75f, 1f, 540..660),
            Triple(2.25f, 1.3f, 815..835),
            Triple(2.625f, 1f, 820..980),
            Triple(2.625f, 1.3f, 683..790),
            Triple(3.15625f, 1.15f, 1070..1090),
        ).forEach { (density, scale, barWidths) ->
            var barWidth by mutableStateOf(barWidths.first)
            fontScale = scale
            runNavigation(
                width = barWidths.last,
                height = 400,
                pixelsPerDp = density,
                content = { Box(Modifier.layout(exactWidth { barWidth })) { PhoneBars() } },
            ) {
                barWidths.forEach { width ->
                    barWidth = width
                    waitForIdle()
                    assertEquals(width, onNodeWithTag(NAVIGATION).fetchSemanticsNode().size.width)
                    cutWords += WORDS.filter { isCut(it) }.map { "$it at $width px, density $density, text $scale" }
                }
            }
        }
        assertEquals(emptyList(), cutWords.toList())
    }

    @Test
    fun `In a narrower window the words shrink before one is cut`() {
        fontScale = 2f
        runNavigation(width = 260, height = 640, content = { PhoneBars() }) {
            WORDS.forEach { word -> assertFalse(isCut(word), word) }
            assertTrue(textLayout("Evaluations").layoutInput.style.fontSize < 13.sp)
        }
        // Too narrow for any size: shows that the check above can fail.
        runNavigation(width = 160, height = 640, content = { PhoneBars() }) {
            assertTrue(WORDS.any { isCut(it) })
            onNodeWithTag(NAVIGATION).assertHeightIsEqualTo(104.dp)
        }
    }

    @Test
    fun `The words stop growing at 130 percent`() = runNavigation(width = 320, height = 640, content = { PhoneBars() }) {
        val normal = textLayout("Evaluations").layoutInput.style.fontSize
        fontScale = 1.3f
        waitForIdle()
        val large = textLayout("Evaluations").size
        fontScale = 2f
        waitForIdle()

        val huge = textLayout("Evaluations")
        assertEquals(large, huge.size)
        assertEquals(normal, huge.layoutInput.style.fontSize)
        assertEquals(1.3f, huge.layoutInput.density.fontScale)
    }

    @Test
    fun `Both side rails together are 120 dp wide`() = runNavigation(width = 640, height = 360, content = { SideRails() }) {
        forEveryTextSizeAndPart {
            onNodeWithTag(NAVIGATION).assertWidthIsEqualTo(120.dp).assertHeightIsEqualTo(360.dp)
        }
    }

    @Test
    fun `The inset beside the side rails counts once`() = runNavigation(
        width = 640,
        height = 360,
        systemBars = PlatformInsets(left = 48),
        content = { SideRails() },
    ) {
        onNodeWithTag(NAVIGATION).assertWidthIsEqualTo(168.dp)
    }

    private fun ComposeUiTest.forEveryTextSizeAndPart(check: () -> Unit) = listOf(1f, 1.3f, 1.49f, 1.5f, 2f).forEach { scale ->
        RubricPart.entries.forEach { part ->
            fontScale = scale
            selectedPart = part
            waitForIdle()
            check()
        }
    }

    /** Not by `didOverflowWidth`: the layout that semantics hands out has the width of the constraints, not of the word. */
    private fun ComposeUiTest.isCut(word: String): Boolean =
        textLayout(word).run { ceil(multiParagraph.maxIntrinsicWidth) > size.width }

    private fun ComposeUiTest.textLayout(word: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        onNodeWithText(word, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    private fun exactWidth(width: () -> Int): MeasureScope.(Measurable, Constraints) -> MeasureResult = { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = width(), maxWidth = width()))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    @Composable
    private fun PhoneBars() = Column(Modifier.testTag(NAVIGATION)) {
        PartsBar(selected = selectedPart, onSelect = {}, colors = neutralPartsColors())
        IconNavigationBar(
            selected = Destinations.RubricsAndClasses,
            onSelect = {},
            containerColor = Color.White,
            colors = compactNavigationBarColors(),
        )
    }

    @Composable
    private fun SideRails() = Row(Modifier.testTag(NAVIGATION)) {
        AppNavigationRail(
            layout = NavigationLayout.LowRail,
            selected = Destinations.RubricsAndClasses,
            onSelect = {},
            containerColor = Color.White,
            colors = compactNavigationBarColors(),
        )
        PartsSideRail(
            width = checkNotNull(NavigationLayout.LowRail.partsRailWidth),
            selected = selectedPart,
            onSelect = {},
            colors = neutralPartsColors(),
        )
    }

    /** [width] and [height] in pixels, which are dp as long as [pixelsPerDp] is 1. */
    private fun runNavigation(
        width: Int,
        height: Int,
        pixelsPerDp: Float = 1f,
        systemBars: PlatformInsets = PlatformInsets.Zero,
        content: @Composable () -> Unit,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = width, height = height) {
        val windowInsets = object : PlatformWindowInsets {
            override val systemBars = systemBars
        }
        setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(pixelsPerDp, fontScale),
                LocalPlatformWindowInsets provides windowInsets,
            ) {
                AppTheme { Box(Modifier.fillMaxSize()) { content() } }
            }
        }
        waitForIdle()
        block()
    }

    private companion object {
        const val NAVIGATION = "navigation"
        val WORDS = listOf("Evaluations", "Rubrics", "Classes")
    }
}
