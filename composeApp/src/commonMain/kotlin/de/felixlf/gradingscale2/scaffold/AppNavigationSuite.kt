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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.account.AccountSlots
import de.felixlf.gradingscale2.navigation.AppNavController
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.navigation.isEditing
import de.felixlf.gradingscale2.uicomponents.LocalSettingsMark
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalContentWidth
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalListNotice
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalListTopBarExtras
import de.felixlf.gradingscale2.uicomponents.adaptive.currentWindowHeight
import de.felixlf.gradingscale2.uicomponents.adaptive.currentWindowWidth
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor

private const val SURFACE_ELEVATION_DP = 3

/** On the one of the three places that shows the parts. */
private val partsAnchor = Modifier.coachMarkAnchor(CoachMarkTarget.RubricParts)

/**
 * Hosts the app content and, on every screen, the top-level navigation UI: bars at the bottom or rails, by
 * [NavigationLayout]. In "Rubrics & Classes" its three parts are there too: in a second bar, inside the rail, or in a
 * second rail, coloured while something is edited ([isEditing]). Only windows and the open keyboard may cover them. Tells
 * the content how much width the rails leave ([LocalContentWidth]). [account] is null in a build without accounts; else its
 * mark stands on every gear, in the rails and in the content. The suite never asks Koin itself, so it stays drawable without it.
 */
@Composable
internal fun AppNavigationSuite(
    appNavController: AppNavController,
    modifier: Modifier = Modifier,
    account: AccountSlots? = null,
    onOpenSettings: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val state = appNavController.state
    val litPart = state.part.takeIf { state.tab == Destinations.RubricsAndClasses }
    val layout = currentNavigationLayout()
    val showsBars = layout == NavigationLayout.BottomBar
    var barsHeight by remember { mutableIntStateOf(0) }
    CompositionLocalProvider(LocalSettingsMark provides account?.settingsMark) {
        Column(modifier = modifier) {
            Surface(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.background) {
                Row {
                    NavigationRails(layout, state.tab, litPart, appNavController, railFooter(layout, onOpenSettings))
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
                        CompositionLocalProvider(
                            LocalContentWidth provides contentWidth,
                            LocalListTopBarExtras provides rememberListTopBarExtras(account, layout, onOpenSettings),
                            LocalListNotice provides account?.listNotice,
                            content = content,
                        )
                    }
                }
            }
            if (showsBars) {
                // Measured together: the content must know how much of the bottom both bars cover.
                Column(modifier = Modifier.coachMarkAnchor(CoachMarkTarget.MainNavigation).onSizeChanged { barsHeight = it.height }) {
                    NavigationBars(state.tab, litPart, appNavController)
                }
            }
        }
    }
}

/** One call of the main rail for every layout and tab, so it keeps its focus and scroll place when the parts appear. */
@Composable
private fun NavigationRails(
    layout: NavigationLayout,
    litTab: Destinations,
    litPart: RubricPart?,
    appNavController: AppNavController,
    footer: @Composable () -> Unit,
) {
    if (layout.railWidth == null) return
    val partsRailWidth = layout.partsRailWidth
    val isEditing = isEditing(appNavController.current)
    AppNavigationRail(
        layout = layout,
        selected = litTab,
        onSelect = appNavController::selectTab,
        containerColor = mainNavigationColor(),
        colors = compactNavigationBarColors(),
        modifier = Modifier.coachMarkAnchor(CoachMarkTarget.MainNavigation),
        belowSelected = {
            if (litPart != null && partsRailWidth == null) {
                val colors = if (isEditing) editingPartsColors() else neutralRailPartsColors()
                RailPartsGroup(layout, litPart, { appNavController.tapPart(it, litPart) }, colors, partsAnchor)
            }
        },
        footer = footer,
    )
    if (litPart != null && partsRailWidth != null) {
        PartsSideRail(partsRailWidth, litPart, { appNavController.tapPart(it, litPart) }, partsColors(isEditing), partsAnchor)
    }
}

/** The main bar gives up its labels for the second bar, so both together leave enough of a small phone. */
@Composable
private fun NavigationBars(litTab: Destinations, litPart: RubricPart?, appNavController: AppNavController) {
    val containerColor = mainNavigationColor()
    if (litPart == null) {
        CompactNavigationBar(litTab, appNavController::selectTab, containerColor, compactNavigationBarColors())
    } else {
        PartsBar(litPart, { appNavController.tapPart(it, litPart) }, partsColors(isEditing(appNavController.current)), partsAnchor)
        IconNavigationBar(litTab, appNavController::selectTab, containerColor, compactNavigationBarColors())
    }
}

/** [litPart] as drawn, when the user tapped. Of two taps in one frame the second is no tap on the lit part and closes nothing. */
private fun AppNavController.tapPart(part: RubricPart, litPart: RubricPart) =
    if (part == litPart && part == state.part) tapOnLitPart() else selectPart(part)

@Composable
private fun partsColors(isEditing: Boolean): PartsNavigationColors = if (isEditing) editingPartsColors() else neutralPartsColors()

@Composable
private fun mainNavigationColor(): Color = MaterialTheme.colorScheme.surfaceColorAtElevation(SURFACE_ELEVATION_DP.dp)

@Composable
internal fun currentNavigationLayout(): NavigationLayout = NavigationLayout.forWindow(
    width = currentWindowWidth(),
    height = currentWindowHeight(),
    isTabletop = currentWindowAdaptiveInfoV2().windowPosture.isTabletop,
)

/** Both sides: the rail stands beside the start inset, and [PersistentScaffold] pads the content for the end inset. */
@Composable
private fun currentSideInsets(): Dp {
    val insets = ScaffoldDefaults.contentWindowInsets
    val layoutDirection = LocalLayoutDirection.current
    return with(LocalDensity.current) { (insets.getLeft(this, layoutDirection) + insets.getRight(this, layoutDirection)).toDp() }
}
