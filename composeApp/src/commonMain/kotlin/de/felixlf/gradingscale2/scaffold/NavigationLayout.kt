package de.felixlf.gradingscale2.scaffold

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

/** Which navigation a window gets. [railWidth] is the whole rail with its border, without the system's side insets. */
internal enum class NavigationLayout(
    val railWidth: Dp?,
    val showsRailLabels: Boolean,
) {
    None(railWidth = null, showsRailLabels = false),
    BottomBar(railWidth = null, showsRailLabels = false),

    /** A phone on its side: every dp of width counts and labels do not fit the height. */
    LowRail(railWidth = 60.dp, showsRailLabels = false),
    IconRail(railWidth = 80.dp, showsRailLabels = false),
    LabelRail(railWidth = 80.dp, showsRailLabels = true),
    ;

    /** Unspecified without a rail: then the content has the window's width. */
    fun contentWidth(windowWidth: Dp, sideInsets: Dp): Dp =
        if (railWidth == null) Dp.Unspecified else (windowWidth - railWidth - sideInsets).coerceAtLeast(0.dp)

    companion object {
        private val RAIL_MIN_WIDTH: Dp = WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND.dp
        private val LOW_WINDOW_BELOW: Dp = WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND.dp

        /** All items with two-line labels at the largest label size fit from here (#68 AC-5). */
        private val RAIL_LABELS_MIN_HEIGHT: Dp = 640.dp

        /** [isTabletop]: a half-folded device keeps the bar on its lower half, in reach of both hands. */
        fun forWindow(width: Dp, height: Dp, isTabletop: Boolean = false): NavigationLayout = when {
            height < LOW_WINDOW_BELOW -> LowRail
            width < RAIL_MIN_WIDTH || isTabletop -> BottomBar
            height < RAIL_LABELS_MIN_HEIGHT -> IconRail
            else -> LabelRail
        }
    }
}
