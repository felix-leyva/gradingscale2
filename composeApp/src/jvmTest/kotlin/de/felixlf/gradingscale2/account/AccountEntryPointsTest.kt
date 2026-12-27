package de.felixlf.gradingscale2.account

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.RubricPart
import org.koin.core.module.Module
import kotlin.test.Test
import kotlin.test.assertEquals

/** Where the account shows in the whole app, with the real lists of rubrics, evaluations and classes. */
@OptIn(ExperimentalTestApi::class)
class AccountEntryPointsTest {
    private val account = AccountProbes()

    private fun app(vararg modules: Module) = NavTestApp(EvaluationTestWorld("Ana").modules + modules)

    private val appWithAccounts = app(account.entries, account.switchedOn)

    /** Opens every tab, and every part of the one that has some. */
    private fun ComposeUiTest.onEveryPlace(
        app: NavTestApp,
        check: (Destinations, RubricPart?) -> Unit,
    ) = Destinations.entries.forEach { tab ->
        with(app) { navigate { selectTab(tab) } }
        if (tab == Destinations.RubricsAndClasses) {
            RubricPart.entries.forEach { part ->
                with(app) { navigate { selectPart(part) } }
                check(tab, part)
            }
        } else {
            check(tab, null)
        }
    }

    private fun ComposeUiTest.assertCount(tag: String, expected: Int, place: String) =
        assertEquals(expected, onAllNodesWithTag(tag).fetchSemanticsNodes().size, "$tag at $place")

    /** Nothing overrides the switch here: the app of the tests has it off, as a release. */
    @Test
    fun withTheSwitchOff_noTabAndNoPartOffersAnAccount() = listOf(400 to 900, 1280 to 800, 640 to 360).forEach { (width, height) ->
        val app = app(accountTripwires)
        app.run(widthDp = width, heightDp = height) {
            onEveryPlace(app) { _, _ ->
                listOf("Sign in", "Account", "Delete account").forEach { text ->
                    onAllNodes(hasText(text, substring = true) or hasContentDescription(text, substring = true)).assertCountEquals(0)
                }
            }
        }
    }

    @Test
    fun onAPhone_onlyTheTitleOfTheListsHasTheButton() = appWithAccounts.run(widthDp = 400, heightDp = 900) {
        onEveryPlace(appWithAccounts) { tab, part ->
            assertCount(AccountProbes.BUTTON, if (part == null) 0 else 1, "$tab $part")
            assertCount(AccountProbes.RAIL_ITEM, 0, "$tab $part")
        }
    }

    @Test
    fun withARail_onlyTheMainRailHasTheItem_withALabelWhereTheTabsHaveOne() =
        listOf(Triple(1280, 800, 79), Triple(1280, 560, 79), Triple(640, 360, 59)).forEach { (width, height, itemWidth) ->
            val app = app(account.entries, account.switchedOn)
            app.run(widthDp = width, heightDp = height) {
                onEveryPlace(app) { tab, part ->
                    assertCount(AccountProbes.BUTTON, 0, "$tab $part")
                    assertCount(AccountProbes.RAIL_ITEM, 1, "$tab $part")
                    onNodeWithTag(AccountProbes.RAIL_ITEM).assertLeftPositionInRootIsEqualTo(0.dp).assertWidthIsEqualTo(itemWidth.dp)
                    if (height == 800) {
                        onNodeWithTag(AccountProbes.RAIL_ITEM).assertTextEquals(AccountProbes.LABEL)
                    } else {
                        onNodeWithText(AccountProbes.LABEL).assertDoesNotExist()
                    }
                }
            }
        }

    @Test
    fun theWindowStaysOpen_whenTheTabOrTheSizeOfTheAppWindowChanges() = appWithAccounts.run(widthDp = 400, heightDp = 900) {
        with(appWithAccounts) {
            navigate { selectTab(Destinations.RubricsAndClasses) }
            onNodeWithTag(AccountProbes.BUTTON).performClick()
            waitForIdle()

            navigate { selectTab(Destinations.GradeScaleCalculator) }
            assertCount(AccountProbes.WINDOW, 1, "another tab")
            resizeWindow(1280, 800)
            assertCount(AccountProbes.WINDOW, 1, "a wide window")
            onNodeWithTag(AccountProbes.RAIL_ITEM).performClick()
            waitForIdle()

            assertCount(AccountProbes.WINDOW, 1, "a second tap")
            assertEquals(1, account.createdWindows)
        }
    }

    @Test
    fun theExpiredNotice_standsInTheListsWithAndWithoutARail_butNotInALowWindow() {
        account.isExpired = true
        listOf(Triple(400, 900, 1), Triple(1280, 800, 1), Triple(640, 360, 0)).forEach { (width, height, expected) ->
            val app = app(account.entries, account.switchedOn)
            app.run(widthDp = width, heightDp = height) {
                onEveryPlace(app) { tab, part ->
                    assertCount(AccountProbes.NOTICE, if (part == null) 0 else expected, "$tab $part, $width x $height")
                }
            }
        }
    }
}
