package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.navigation.AppNavController
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalContentWidth
import de.felixlf.gradingscale2.uicomponents.adaptive.currentWindowWidth

private const val SURFACE_ELEVATION_DP = 3

/**
 * Hosts the app content and the top-level navigation UI: bars at the bottom or rails, by [NavigationLayout]. In "Rubrics &
 * Classes" its three parts are there too: in a second bar, inside the rail, or in a second rail. Tells the content how
 * much width the rails leave ([LocalContentWidth]).
 */
@Composable
internal fun AppNavigationSuite(
    appNavController: AppNavController,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state = appNavController.state
    val litPart = state.part.takeIf { state.tab == Destinations.RubricsAndClasses }
    // Routes above a main tab or above the list of a part (wizard, editor, grading) show no bar / rail.
    val isRoot = appNavController.current is Destinations || appNavController.current is RubricPart
    val layout = if (isRoot) currentNavigationLayout() else NavigationLayout.None
    val showsBars = layout == NavigationLayout.BottomBar
    var barsHeight by remember { mutableIntStateOf(0) }
    Column(modifier = modifier) {
        Surface(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.background) {
            Row {
                NavigationRails(layout, state.tab, litPart, appNavController)
                // Same tree in every layout, so resizing the window never recreates the content. The bars already fill
                // the bottom of the window, system navigation bar included, so the content does not pad for that part
                // again: with the keyboard open it ends right above it, and the keyboard covers the bars. The rail does
                // the same with the start side.
                val coveredByBars = if (showsBars) with(LocalDensity.current) { barsHeight.toDp() } else 0.dp
                val coveredByRail = if (layout.railWidth != null) {
                    Modifier.consumeWindowInsets(NavigationRailDefaults.windowInsets.only(WindowInsetsSides.Start))
                } else {
                    Modifier
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(coveredByRail)
                        .consumeWindowInsets(PaddingValues(bottom = coveredByBars))
                        .imePadding(),
                ) {
                    val contentWidth = layout.contentWidth(currentWindowWidth(), currentSideInsets(), showsParts = litPart != null)
                    CompositionLocalProvider(LocalContentWidth provides contentWidth, content = content)
                }
            }
        }
        if (showsBars) {
            // Measured together: the content must know how much of the bottom both bars cover.
            Column(modifier = Modifier.onSizeChanged { barsHeight = it.height }) {
                NavigationBars(state.tab, litPart, appNavController)
            }
        }
    }
}

/** One call of the main rail for every layout and tab, so it keeps its focus and scroll place when the parts appear. */
@Composable
private fun NavigationRails(layout: NavigationLayout, litTab: Destinations, litPart: RubricPart?, appNavController: AppNavController) {
    if (layout.railWidth == null) return
    val partsRailWidth = layout.partsRailWidth
    AppNavigationRail(
        layout = layout,
        selected = litTab,
        onSelect = appNavController::selectTab,
        containerColor = mainNavigationColor(),
        colors = compactNavigationBarColors(),
        belowSelected = {
            if (litPart != null && partsRailWidth == null) {
                RailPartsGroup(layout, litPart, appNavController::selectPart, neutralRailPartsColors())
            }
        },
    )
    if (litPart != null && partsRailWidth != null) {
        PartsSideRail(partsRailWidth, litPart, appNavController::selectPart, neutralPartsColors())
    }
}

/** The main bar gives up its labels for the second bar, so both together leave enough of a small phone. */
@Composable
private fun NavigationBars(litTab: Destinations, litPart: RubricPart?, appNavController: AppNavController) {
    val containerColor = mainNavigationColor()
    if (litPart == null) {
        CompactNavigationBar(litTab, appNavController::selectTab, containerColor, compactNavigationBarColors())
    } else {
        PartsBar(litPart, appNavController::selectPart, neutralPartsColors())
        IconNavigationBar(litTab, appNavController::selectTab, containerColor, compactNavigationBarColors())
    }
}

@Composable
private fun mainNavigationColor(): Color = MaterialTheme.colorScheme.surfaceColorAtElevation(SURFACE_ELEVATION_DP.dp)

@Composable
private fun currentNavigationLayout(): NavigationLayout = NavigationLayout.forWindow(
    width = currentWindowWidth(),
    height = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() },
    isTabletop = currentWindowAdaptiveInfoV2().windowPosture.isTabletop,
)

/** Both sides: the rail stands beside the start inset, and [PersistentScaffold] pads the content for the end inset. */
@Composable
private fun currentSideInsets(): Dp {
    val insets = ScaffoldDefaults.contentWindowInsets
    val layoutDirection = LocalLayoutDirection.current
    return with(LocalDensity.current) { (insets.getLeft(this, layoutDirection) + insets.getRight(this, layoutDirection)).toDp() }
}
