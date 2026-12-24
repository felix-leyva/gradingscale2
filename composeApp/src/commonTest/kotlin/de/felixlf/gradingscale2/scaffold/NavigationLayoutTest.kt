package de.felixlf.gradingscale2.scaffold

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlin.test.Test
import kotlin.test.assertEquals

class NavigationLayoutTest {
    @Test
    fun rail_startsAt600Wide() {
        assertEquals(NavigationLayout.BottomBar, NavigationLayout.forWindow(width = 599.dp, height = 800.dp))
        assertEquals(NavigationLayout.LabelRail, NavigationLayout.forWindow(width = 600.dp, height = 800.dp))
    }

    @Test
    fun lowRail_belowHeight480_atEveryWidth_andAnotherOneBelow600Wide() {
        assertEquals(NavigationLayout.LowRail, NavigationLayout.forWindow(width = 640.dp, height = 479.dp))
        assertEquals(NavigationLayout.IconRail, NavigationLayout.forWindow(width = 640.dp, height = 480.dp))
        assertEquals(NavigationLayout.LowRail, NavigationLayout.forWindow(width = 600.dp, height = 479.dp))
        assertEquals(NavigationLayout.LowNarrowRail, NavigationLayout.forWindow(width = 599.dp, height = 479.dp))
        assertEquals(NavigationLayout.LowNarrowRail, NavigationLayout.forWindow(width = 320.dp, height = 300.dp))
        assertEquals(NavigationLayout.BottomBar, NavigationLayout.forWindow(width = 400.dp, height = 480.dp))
        assertEquals(NavigationLayout.LowRail, NavigationLayout.forWindow(width = 1280.dp, height = 479.dp))
    }

    @Test
    fun railLabels_startAt640High() {
        assertEquals(NavigationLayout.IconRail, NavigationLayout.forWindow(width = 1280.dp, height = 639.dp))
        assertEquals(NavigationLayout.LabelRail, NavigationLayout.forWindow(width = 1280.dp, height = 640.dp))
        assertEquals(
            listOf(NavigationLayout.LabelRail),
            NavigationLayout.entries.filter { it.showsRailLabels },
        )
    }

    @Test
    fun tabletop_keepsTheBar_exceptInALowWindow() {
        assertEquals(NavigationLayout.BottomBar, NavigationLayout.forWindow(width = 900.dp, height = 800.dp, isTabletop = true))
        assertEquals(NavigationLayout.LowRail, NavigationLayout.forWindow(width = 900.dp, height = 479.dp, isTabletop = true))
    }

    @Test
    fun contentWidth_isTheWindowWithoutTheRail() {
        fun contentWidth(
            window: Dp,
        ) = NavigationLayout.forWindow(window, height = 800.dp).contentWidth(window, sideInsets = 0.dp, showsParts = true)

        assertEquals(520.dp, contentWidth(600.dp))
        assertEquals(759.dp, contentWidth(839.dp))
        assertEquals(760.dp, contentWidth(840.dp))
        assertEquals(839.dp, contentWidth(919.dp))
        assertEquals(840.dp, contentWidth(920.dp))
        assertEquals(1200.dp, contentWidth(1280.dp))
        assertEquals(760.dp, NavigationLayout.IconRail.contentWidth(840.dp, sideInsets = 0.dp, showsParts = true))
    }

    /** The other rails have the parts inside, so they never take more. */
    @Test
    fun contentWidth_onlyThePhoneOnItsSideHasASecondRailForTheParts() {
        fun contentWidth(layout: NavigationLayout, window: Dp, showsParts: Boolean, sideInsets: Dp = 0.dp) =
            layout.contentWidth(window, sideInsets, showsParts)

        assertEquals(580.dp, contentWidth(NavigationLayout.LowRail, 640.dp, showsParts = false))
        assertEquals(520.dp, contentWidth(NavigationLayout.LowRail, 640.dp, showsParts = true))
        assertEquals(472.dp, contentWidth(NavigationLayout.LowRail, 640.dp, showsParts = true, sideInsets = 48.dp))
        listOf(NavigationLayout.LowNarrowRail, NavigationLayout.IconRail, NavigationLayout.LabelRail).forEach { layout ->
            assertEquals(contentWidth(layout, 500.dp, showsParts = false), contentWidth(layout, 500.dp, showsParts = true), layout.name)
        }
        assertEquals(300.dp, contentWidth(NavigationLayout.LowNarrowRail, 360.dp, showsParts = true))
    }

    /** With two rails a list turns into its desktop layout 40 dp later than beside one of 80 dp. */
    @Test
    fun desktopLayout_startsAt960InALowWindowWithParts() {
        fun layout(window: Dp) =
            AdaptiveLayout.forContentWidth(
                NavigationLayout.forWindow(window, height = 479.dp).contentWidth(window, 0.dp, showsParts = true),
            )
        assertEquals(AdaptiveLayout.Phone, layout(959.dp))
        assertEquals(AdaptiveLayout.Desktop, layout(960.dp))
    }

    @Test
    fun contentWidth_subtractsTheSideInsets() {
        assertEquals(532.dp, NavigationLayout.LowRail.contentWidth(windowWidth = 640.dp, sideInsets = 48.dp, showsParts = false))
        assertEquals(0.dp, NavigationLayout.LabelRail.contentWidth(windowWidth = 100.dp, sideInsets = 48.dp, showsParts = false))
    }

    @Test
    fun contentWidth_isUnspecifiedWithoutARail() {
        assertEquals(Dp.Unspecified, NavigationLayout.BottomBar.contentWidth(windowWidth = 360.dp, sideInsets = 48.dp, showsParts = true))
        assertEquals(Dp.Unspecified, NavigationLayout.None.contentWidth(windowWidth = 1280.dp, sideInsets = 0.dp, showsParts = true))
    }

    @Test
    fun scrollToShow_movesOnlyAsFarAsNeeded() {
        assertEquals(30, scrollToShow(itemTop = 30, itemBottom = 80, viewportHeight = 100, current = 30))
        assertEquals(20, scrollToShow(itemTop = 30, itemBottom = 120, viewportHeight = 100, current = 20))
        assertEquals(21, scrollToShow(itemTop = 30, itemBottom = 121, viewportHeight = 100, current = 20))
        assertEquals(30, scrollToShow(itemTop = 30, itemBottom = 80, viewportHeight = 100, current = 31))
        assertEquals(30, scrollToShow(itemTop = 30, itemBottom = 200, viewportHeight = 100, current = 0))
    }
}
