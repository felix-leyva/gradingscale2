package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min

/**
 * Splits the desktop row like the design (24 dp padding, 24 dp gaps, 220 dp rail, main basis 440 / max 680, aside
 * takes the rest) but never lets the aside drop below 440 dp: LevelsGradePreview breaks long SEP grade names mid-word
 * below that (#19 follow-up). Below the three-pane minimum (1196 dp) the aside is hidden (OQ-5).
 */
internal data class DesktopWizardWidths(
    val main: Dp,
    val aside: Dp?,
) {
    companion object {
        val PADDING: Dp = 24.dp
        val GAP: Dp = 24.dp
        val RAIL: Dp = 220.dp
        val MIN_ASIDE: Dp = 440.dp
        val MIN_MAIN: Dp = 440.dp
        val MAX_MAIN: Dp = 680.dp

        /** Design flex bases (main 440 + aside 300): space beyond them is shared half-half, as at 1440 dp. */
        private val FLEX_BASIS: Dp = 740.dp

        /** 1196 dp = 2·24 + 220 + 2·24 + 440 + 440. */
        val THREE_PANE_MIN: Dp = PADDING * 2 + RAIL + GAP * 2 + MIN_MAIN + MIN_ASIDE

        /** [containerWidth] = the full width of the wizard body (the 24 dp paddings are included in the maths). */
        fun forContainer(containerWidth: Dp, showsAside: Boolean): DesktopWizardWidths {
            if (!showsAside || containerWidth < THREE_PANE_MIN) {
                return DesktopWizardWidths(main = (containerWidth - PADDING * 2 - RAIL - GAP).coerceAtLeast(0.dp), aside = null)
            }
            val available = containerWidth - PADDING * 2 - RAIL - GAP * 2
            val flexMain = MIN_MAIN + (available - FLEX_BASIS) / 2
            val main = min(MAX_MAIN, min(max(MIN_MAIN, flexMain), available - MIN_ASIDE))
            return DesktopWizardWidths(main = main, aside = available - main)
        }
    }
}
