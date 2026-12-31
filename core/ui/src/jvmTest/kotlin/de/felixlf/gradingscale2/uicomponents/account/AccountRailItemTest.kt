package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The word below the account button of a rail stays whole in German and Spanish with large text (#421). The word has no
 * semantics of its own, so the tests read it off the height of the item: a second line makes it taller.
 */
@OptIn(ExperimentalTestApi::class)
class AccountRailItemTest {
    private val deviceLocale = Locale.getDefault()
    private var indicator by mutableStateOf(AccountIndicator.SignedIn)
    private var showLabel by mutableStateOf(true)
    private var fontScale by mutableStateOf(1f)
    private var width by mutableStateOf(RAIL)

    @BeforeTest
    fun german() = Locale.setDefault(Locale.GERMAN)

    @AfterTest
    fun restoreLocale() = Locale.setDefault(deviceLocale)

    private fun item(block: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                AppTheme {
                    AccountRailItem(indicator, initial = "F", showLabel, onClick = {}, Modifier.width(width).testTag("item"))
                }
            }
        }
        block()
    }

    private fun ComposeUiTest.heightOf(indicator: AccountIndicator, fontScale: Float, width: Dp = RAIL, showLabel: Boolean = true): Dp {
        this@AccountRailItemTest.indicator = indicator
        this@AccountRailItemTest.fontScale = fontScale
        this@AccountRailItemTest.width = width
        this@AccountRailItemTest.showLabel = showLabel
        waitForIdle()
        return onNodeWithTag("item").getUnclippedBoundsInRoot().let { it.bottom - it.top }
    }

    /** "Anmelden" and "Synchron" broke in the middle; "Konto" is short and always fitted. */
    @Test
    fun aLongWordTakesOneLine_asAShortOne() = item {
        listOf(1.3f, 2f).forEach { scale ->
            val short = heightOf(AccountIndicator.SignedIn, scale)
            listOf(AccountIndicator.SignedOut, AccountIndicator.Synced, AccountIndicator.Expired).forEach { indicator ->
                val long = heightOf(indicator, scale)
                assertTrue(long <= short, "$indicator at $scale: $long, one line is $short")
            }
        }
    }

    @Test
    fun largerText_neverMakesTheWordSmaller() = item {
        AccountIndicator.entries.forEach { indicator ->
            val normal = heightOf(indicator, 1f)
            val large = heightOf(indicator, 2f)
            assertTrue(large >= normal, "$indicator: $large at 200 %, $normal at 100 %")
            assertTrue(normal > heightOf(indicator, 1f, showLabel = false), "$indicator has no word at 100 %")
        }
    }

    @Test
    fun aWordThatWouldBreak_isLeftOut_andStillSaid() = item {
        val bare = heightOf(AccountIndicator.SignedOut, 2f, width = 44.dp, showLabel = false)

        assertTrue(heightOf(AccountIndicator.SignedOut, 2f, width = 44.dp) <= bare)
        onNodeWithTag("item").assertContentDescriptionContains("Anmelden")
    }

    private companion object {
        /** The rail without its border. */
        val RAIL = 79.dp
    }
}
