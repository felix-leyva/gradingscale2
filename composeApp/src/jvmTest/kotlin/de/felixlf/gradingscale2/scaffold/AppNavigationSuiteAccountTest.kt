package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.account.AccountSlots
import de.felixlf.gradingscale2.account.settingsGear
import de.felixlf.gradingscale2.navigation.AppNavControllerImpl
import de.felixlf.gradingscale2.navigation.AppNavState
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.account.AccountIndicator
import de.felixlf.gradingscale2.uicomponents.account.AccountWarningMark
import de.felixlf.gradingscale2.uicomponents.adaptive.ListNotice
import kotlin.test.Test
import kotlin.test.assertTrue

/** The gear with the mark of the account must not push the tabs away; without a mark see [AppNavigationSuiteTest]. */
@OptIn(ExperimentalTestApi::class)
class AppNavigationSuiteAccountTest {
    private var windowSize by mutableStateOf(IntSize(1280, 640))
    private val windowInfo = object : WindowInfo {
        override val isWindowFocused = true
        override val containerSize get() = windowSize
    }
    private val controller = AppNavControllerImpl(AppNavState.Start)
    private val account = AccountSlots(
        settingsMark = { AccountWarningMark(AccountIndicator.Expired) },
        settingsRow = {},
        expiredNotice = {},
        listNotice = ListNotice { _, content -> content() },
    )

    /** Every tab, and every part of the one that has some. */
    private val places = Destinations.entries.flatMap { tab ->
        val parts = if (tab == Destinations.RubricsAndClasses) RubricPart.entries else listOf(RubricPart.entries.first())
        parts.map { tab to it }
    }

    @Test
    fun theGearWithItsMarkIsVisibleAndTheSelectedTabToo() = listOf(1f, 2f).forEach { fontScale ->
        runDesktopComposeUiTest(width = 1280, height = 900) {
            setContent {
                CompositionLocalProvider(LocalWindowInfo provides windowInfo, LocalDensity provides Density(1f, fontScale)) {
                    AppTheme {
                        AppNavigationSuite(controller, Modifier.requiredSize(windowSize.width.dp, windowSize.height.dp), account) {}
                    }
                }
            }
            listOf(1280 to 640, 1280 to 480, 640 to 312).forEach { (width, height) ->
                windowSize = IntSize(width, height)
                places.forEach { (tab, part) ->
                    controller.selectTab(tab)
                    controller.selectPart(part)
                    waitForIdle()
                    val place = "$width x $height at $fontScale, $tab, $part"

                    val item = onNode(settingsGear and hasStateDescription("Account, sign-in expired"))
                        .assert(!isSelectable()).assertHeightIsAtLeast(48.dp)
                        .getUnclippedBoundsInRoot()
                    assertTrue(item.top >= 0.dp && item.bottom <= height.dp, "$place: item $item")
                    val selected = onAllNodes(isSelected())
                    selected.fetchSemanticsNodes().indices.map { selected[it].getUnclippedBoundsInRoot() }.forEach { bounds ->
                        val end = if (bounds.left < item.right) item.top else height.dp
                        assertTrue(bounds.top >= 0.dp && bounds.bottom <= end, "$place: selected $bounds, item $item")
                    }
                }
            }
        }
    }
}
