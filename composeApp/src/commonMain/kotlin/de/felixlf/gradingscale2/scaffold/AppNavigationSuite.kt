package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItemColors
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import de.felixlf.gradingscale2.navigation.AppNavController
import de.felixlf.gradingscale2.navigation.Destinations
import org.jetbrains.compose.resources.stringResource

private const val SURFACE_ELEVATION_DP = 3

/**
 * Hosts the app content and the top-level navigation UI. The navigation suite automatically switches between a bottom
 * bar and a navigation rail based on the current window size class.
 */
@Composable
fun AppNavigationSuite(
    appNavController: AppNavController,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(SURFACE_ELEVATION_DP.dp)
    val itemColors = appNavigationItemColors()
    val adaptiveInfo = currentWindowAdaptiveInfoV2()
    val customLayoutType = when {
        // Full-screen routes (rubric wizard, rubric overview) show no bar / rail.
        appNavController.current !is Destinations -> NavigationSuiteType.None
        !adaptiveInfo.windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND) ->
            NavigationSuiteType.NavigationRail
        else ->
            NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(adaptiveInfo)
    }

    // Phone bottom bar: the compact bar shows only the selected label (OQ-7 follow-up); rail and drawer are unchanged.
    val isCompactBar = customLayoutType == NavigationSuiteType.NavigationBar ||
        customLayoutType == NavigationSuiteType.ShortNavigationBarCompact
    var compactBarHeight by remember { mutableIntStateOf(0) }
    Column(modifier = modifier) {
        NavigationSuiteScaffold(
            modifier = Modifier.weight(1f),
            layoutType = if (isCompactBar) NavigationSuiteType.None else customLayoutType,
            navigationSuiteColors = NavigationSuiteDefaults.colors(
                navigationBarContainerColor = containerColor,
                navigationRailContainerColor = containerColor,
            ),
            navigationSuiteItems = {
                Destinations.entries.forEach { destination ->
                    item(
                        selected = appNavController.current == destination,
                        onClick = { appNavController.navigateTopLevel(destination) },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = null,
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(destination.label),
                                textAlign = TextAlign.Center,
                            )
                        },
                        colors = itemColors,
                    )
                }
            },
        ) {
            // Same tree in every layout, so resizing the window never recreates the content. The compact bar already
            // fills the bottom of the window, system navigation bar included, so the content does not pad for that part
            // again: with the keyboard open it ends right above it, and the keyboard covers the bar.
            val coveredByBar = if (isCompactBar) with(LocalDensity.current) { compactBarHeight.toDp() } else 0.dp
            Box(modifier = Modifier.consumeWindowInsets(PaddingValues(bottom = coveredByBar)).imePadding()) {
                content()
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
private fun appNavigationItemColors(): NavigationSuiteItemColors {
    val selectedColor = MaterialTheme.colorScheme.onPrimaryContainer
    val indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
    val unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
    return NavigationSuiteDefaults.itemColors(
        navigationBarItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = selectedColor,
            selectedTextColor = selectedColor,
            indicatorColor = indicatorColor,
            unselectedIconColor = unselectedColor,
            unselectedTextColor = unselectedColor,
        ),
        navigationRailItemColors = NavigationRailItemDefaults.colors(
            selectedIconColor = selectedColor,
            selectedTextColor = selectedColor,
            indicatorColor = indicatorColor,
            unselectedIconColor = unselectedColor,
            unselectedTextColor = unselectedColor,
        ),
    )
}
