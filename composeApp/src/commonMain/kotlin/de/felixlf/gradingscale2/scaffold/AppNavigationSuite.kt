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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.navigation.AppNavController
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalContentWidth
import de.felixlf.gradingscale2.uicomponents.adaptive.currentWindowWidth

private const val SURFACE_ELEVATION_DP = 3

/**
 * Hosts the app content and the top-level navigation UI: a bottom bar or a rail, by [NavigationLayout]. Tells the
 * content how much width the rail leaves ([LocalContentWidth]).
 */
@Composable
fun AppNavigationSuite(
    appNavController: AppNavController,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(SURFACE_ELEVATION_DP.dp)
    // Full-screen routes (rubric wizard, rubric overview) show no bar / rail.
    val layout = if (appNavController.current is Destinations) currentNavigationLayout() else NavigationLayout.None
    val isCompactBar = layout == NavigationLayout.BottomBar
    var compactBarHeight by remember { mutableIntStateOf(0) }
    Column(modifier = modifier) {
        Surface(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.background) {
            Row {
                if (layout.railWidth != null) {
                    AppNavigationRail(
                        layout = layout,
                        selected = appNavController.current as? Destinations,
                        onSelect = appNavController::navigateTopLevel,
                        containerColor = containerColor,
                        colors = compactNavigationBarColors(),
                    )
                }
                // Same tree in every layout, so resizing the window never recreates the content. The compact bar
                // already fills the bottom of the window, system navigation bar included, so the content does not pad
                // for that part again: with the keyboard open it ends right above it, and the keyboard covers the bar.
                // The rail does the same with the start side.
                val coveredByBar = if (isCompactBar) with(LocalDensity.current) { compactBarHeight.toDp() } else 0.dp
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
                        .consumeWindowInsets(PaddingValues(bottom = coveredByBar))
                        .imePadding(),
                ) {
                    CompositionLocalProvider(
                        LocalContentWidth provides layout.contentWidth(currentWindowWidth(), currentSideInsets()),
                        content = content,
                    )
                }
            }
        }
        if (isCompactBar) {
            CompactNavigationBar(
                selected = appNavController.current as? Destinations,
                onSelect = appNavController::navigateTopLevel,
                containerColor = containerColor,
                colors = compactNavigationBarColors(),
                modifier = Modifier.onSizeChanged { compactBarHeight = it.height },
            )
        }
    }
}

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
