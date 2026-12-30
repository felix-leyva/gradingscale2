package de.felixlf.gradingscale2.scaffold

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

/**
 * Which navigation a window gets. [railWidth] is the whole rail with its border, without the system's side insets. The
 * parts of "Rubrics & Classes" stand in the same rail, or in a second one of [partsRailWidth] beside it.
 */
internal enum class NavigationLayout(
    val railWidth: Dp?,
    val partsRailWidth: Dp? = null,
    val showsRailLabels: Boolean = false,
) {
    BottomBar(railWidth = null),

    /** A phone on its side: labels do not fit the height, and neither do the main tabs together with the parts. */
    LowRail(railWidth = 60.dp, partsRailWidth = 60.dp),

    /** Low and narrow, as in split screen: a second rail would take a third of the width, so this one scrolls instead. */
    LowNarrowRail(railWidth = 60.dp),
    IconRail(railWidth = 80.dp),
    LabelRail(railWidth = 80.dp, showsRailLabels = true),
    ;

    /** Unspecified without a rail: then the content has the window's width. */
    fun contentWidth(windowWidth: Dp, sideInsets: Dp, showsParts: Boolean): Dp {
        if (railWidth == null) return Dp.Unspecified
        val partsWidth = partsRailWidth?.takeIf { showsParts } ?: 0.dp
        return (windowWidth - railWidth - partsWidth - sideInsets).coerceAtLeast(0.dp)
    }

    companion object {
        private val RAIL_MIN_WIDTH: Dp = WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND.dp
        private val LOW_WINDOW_BELOW: Dp = WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND.dp

        /**
         * The main tabs with two-line labels fit from here at every text size (#68 AC-5). With the parts of "Rubrics & Classes"
         * they fit at the normal text size; with larger text they may scroll above the button at the bottom (#396).
         */
        private val RAIL_LABELS_MIN_HEIGHT: Dp = 640.dp

        /** [isTabletop]: a half-folded device keeps the bar on its lower half, in reach of both hands. */
        fun forWindow(width: Dp, height: Dp, isTabletop: Boolean = false): NavigationLayout = when {
            height < LOW_WINDOW_BELOW -> if (width < RAIL_MIN_WIDTH) LowNarrowRail else LowRail
            width < RAIL_MIN_WIDTH || isTabletop -> BottomBar
            height < RAIL_LABELS_MIN_HEIGHT -> IconRail
            else -> LabelRail
        }
    }
}
