package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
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
import androidx.compose.ui.Modifier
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
            // Same tree in every layout, so resizing the window never recreates the content; the compact bar pads
            // itself for the system navigation bar, so the content must not pad for it again.
            Box(
                modifier = if (isCompactBar) {
                    Modifier.consumeWindowInsets(NavigationBarDefaults.windowInsets.only(WindowInsetsSides.Bottom))
                } else {
                    Modifier
                },
            ) {
                content()
            }
        }
        if (isCompactBar) {
            CompactNavigationBar(
                selected = appNavController.current as? Destinations,
                onSelect = appNavController::navigateTopLevel,
                containerColor = containerColor,
                colors = compactNavigationBarColors(),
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
