package de.felixlf.gradingscale2.settings

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import arrow.core.None
import arrow.core.Some
import arrow.core.right
import de.felixlf.gradingscale2.account.AccountProbes
import de.felixlf.gradingscale2.account.accountTripwires
import de.felixlf.gradingscale2.account.openSettings
import de.felixlf.gradingscale2.account.settingsGear
import de.felixlf.gradingscale2.core.presentation.di.presentationModule
import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.entities.usecases.DeleteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.DeleteWeightedGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.GetAllWeightedGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.ImportRemoteGradeScaleIntoDbUseCase
import de.felixlf.gradingscale2.entities.usecases.SetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.TrackErrorUseCase
import de.felixlf.gradingscale2.entities.usecases.UpsertWeightedGradeUseCase
import de.felixlf.gradingscale2.feature.calculator.di.calculatorFeatureModule
import de.felixlf.gradingscale2.feature.gradescales.di.gradeScalesFeatureModule
import de.felixlf.gradingscale2.feature.importer.di.importerFeatureModule
import de.felixlf.gradingscale2.feature.settings.di.settingsFeatureModule
import de.felixlf.gradingscale2.feature.weightedcalculator.di.weightedCalculatorFeatureModule
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.navigation.TestGradeScales
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Where the app offers the settings (#396), with the real window and the real screens of every tab. Without accounts the
 * tripwires fail a test as soon as anything of accounts is asked for. With them the account windows are probes, and the
 * gear stands in the same places: the settings lead on to the account.
 */
@OptIn(ExperimentalTestApi::class)
class SettingsEntryPointsTest {
    private data class Window(val widthDp: Int, val heightDp: Int, val hasRail: Boolean)

    private val phone = Window(400, 900, hasRail = false)

    /** The third one has the screens of a phone beside a rail. */
    private val windows = listOf(
        phone,
        Window(1280, 800, hasRail = true),
        Window(700, 900, hasRail = true),
        Window(1280, 560, hasRail = true),
        Window(640, 360, hasRail = true),
    )

    /** How a screen leads to the settings. */
    private enum class Way { Gear, MenuItem, Nothing }

    /** A rail has one button for all, and nothing stands beside it. */
    private fun Window.wayFrom(tab: Destinations): Way = if (hasRail) Way.Gear else phoneWayFrom(tab)

    /** Grades List has the scale menu, Import has nothing: every other tab leads there. */
    private fun phoneWayFrom(tab: Destinations) = when (tab) {
        Destinations.GradeScaleList -> Way.MenuItem
        Destinations.GradeScaleCalculator, Destinations.WeightedGradeCalculator, Destinations.RubricsAndClasses -> Way.Gear
        Destinations.GradeImporter -> Way.Nothing
    }

    private fun app(world: EvaluationTestWorld, accounts: AccountProbes?): NavTestApp {
        val accountModules = accounts?.let { listOf(it.entries, it.switchedOn) } ?: listOf(accountTripwires)
        return NavTestApp(world.modules + realTabs(world) + settingsFeatureModule + accountModules)
    }

    private fun worldWithAChosenScale() = EvaluationTestWorld("Ana").apply { lastSelectedScaleId = TestGradeScales.first.id }

    private fun worldWithoutScales() = EvaluationTestWorld("Ana").apply { gradeScales.value = persistentListOf() }

    /** After [EvaluationTestWorld.modules], whose other tabs are empty. */
    private fun realTabs(world: EvaluationTestWorld) = listOf(
        presentationModule,
        gradeScalesFeatureModule,
        calculatorFeatureModule,
        weightedCalculatorFeatureModule,
        importerFeatureModule,
        module {
            single { GetGradeScaleByIdUseCase { id -> world.gradeScales.map { scales -> scales.firstOrNull { it.id == id } } } }
            single { SetLastSelectedGradeScaleIdUseCase { Some(Unit) } }
            single { DeleteGradeScaleUseCase { Some(Unit) } }
            single { GetAllWeightedGradesUseCase { flowOf(persistentListOf()) } }
            single { UpsertWeightedGradeUseCase { Some(1) } }
            single { DeleteWeightedGradeUseCase { Some(Unit) } }
            single { GetRemoteGradeScalesUseCase { persistentListOf<CountryGradingScales>().right() } }
            single { GetRemoteGradeScaleUseCase { error("not used") } }
            single { ImportRemoteGradeScaleIntoDbUseCase { None } }
            single { TrackErrorUseCase { _, _, _ -> } }
        },
    )

    private fun Window.run(
        world: EvaluationTestWorld = worldWithAChosenScale(),
        accounts: AccountProbes? = null,
        block: ComposeUiTest.(app: NavTestApp) -> Unit,
    ) {
        val app = app(world, accounts)
        app.run(widthDp = widthDp, heightDp = heightDp) { block(app) }
    }

    /** Opens every tab, and every part of the one that has some. */
    private fun ComposeUiTest.onEveryPlace(app: NavTestApp, check: (Destinations, RubricPart?) -> Unit) = with(app) {
        Destinations.entries.forEach { tab ->
            navigate { selectTab(tab) }
            if (tab == Destinations.RubricsAndClasses) {
                RubricPart.entries.forEach { part ->
                    navigate { selectPart(part) }
                    check(tab, part)
                }
            } else {
                check(tab, null)
            }
        }
    }

    private fun ComposeUiTest.openWindows(): Int = onAllNodes(isDialog()).fetchSemanticsNodes().size

    private fun ComposeUiTest.assertOpen(place: String) {
        assertEquals(1, openWindows(), place)
        // Import has such a link of its own.
        onNode(hasText(PRIVACY_POLICY) and hasAnyAncestor(isDialog())).assertExists()
    }

    private fun ComposeUiTest.gears(): Int = onAllNodes(settingsGear).fetchSemanticsNodes().size

    /** Inside the gears, which merge what they hold. */
    private fun ComposeUiTest.marks(): Int =
        onAllNodesWithTag(AccountProbes.MARK, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun ComposeUiTest.tapAccountRow() {
        onNodeWithTag(AccountProbes.SETTINGS_ROW).performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.openScaleMenu() {
        onNodeWithContentDescription(SCALE_MENU).performClick()
        waitForIdle()
    }

    /** Never two and never none, but for the two tabs that say otherwise. Accounts add the mark, on every gear. */
    @Test
    fun aRailHasTheOneGearInEveryTab_withoutOneTheScreensHaveIt() = windows.forEach { window ->
        listOf(null, AccountProbes()).forEach { accounts ->
            window.run(accounts = accounts) { app ->
                onEveryPlace(app) { tab, part ->
                    val place = "$window, $tab $part, accounts ${accounts != null}"
                    val expected = if (window.wayFrom(tab) == Way.Gear) 1 else 0
                    assertEquals(expected, gears(), "gears, $place")
                    assertEquals(if (accounts == null) 0 else expected, marks(), "marks, $place")
                }
            }
        }
    }

    /** In the narrow windows with a rail the menu is there too, and must not offer the settings a second time. */
    @Test
    fun theScaleMenuHasTheSettings_onlyWithoutARail() = windows.filter { it.widthDp < 840 }.forEach { window ->
        window.run {
            openScaleMenu()

            onNodeWithText("Delete Grade Scale").assertExists()
            assertEquals(1, gears(), "$window")
        }
    }

    @Test
    fun everyPlaceOpensTheWindow_andBackClosesIt() = windows.forEach { window ->
        listOf(null, AccountProbes()).forEach { accounts ->
            window.run(accounts = accounts) { app ->
                onEveryPlace(app) { tab, part ->
                    val place = "$window, $tab $part, accounts ${accounts != null}"
                    val way = window.wayFrom(tab)
                    if (way == Way.Nothing) return@onEveryPlace
                    assertEquals(0, openWindows())
                    if (way == Way.MenuItem) openScaleMenu()
                    openSettings()
                    assertOpen(place)
                    onAllNodesWithTag(AccountProbes.SETTINGS_ROW).assertCountEquals(if (accounts == null) 0 else 1)
                    if (accounts == null) onNodeWithText(ACCOUNT_AND_SYNC).assertDoesNotExist()

                    with(app.systemKeys) { pressBack() }
                    assertEquals(0, openWindows(), place)
                    assertEquals(0, app.systemKeys.leftAppCount)
                }
            }
        }
    }

    /** Scales are there from the first start on, but none is chosen, so the start screen has no scale menu. */
    @Test
    fun onANewDevice_theStartScreenHasTheGear() = phone.run(world = EvaluationTestWorld("Ana")) { app ->
        assertEquals(Destinations.GradeScaleList, app.controller.state.tab)
        onNodeWithContentDescription(SCALE_MENU).assertDoesNotExist()
        assertEquals(1, gears())

        openSettings()

        assertOpen("a new device")
    }

    @Test
    fun whileTheSettingsAreOpen_noAccountWindowOpensByItself() {
        val accounts = AccountProbes()
        phone.run(accounts = accounts) { app ->
            with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
            assertEquals(true, accounts.isFirstSyncAllowed)

            openSettings()
            assertEquals(false, accounts.isFirstSyncAllowed)
            with(app) { endProcessAndReopen() }
            assertOpen("after the process ended")
            assertEquals(false, accounts.isFirstSyncAllowed)

            with(app.systemKeys) { pressBack() }
            assertEquals(true, accounts.isFirstSyncAllowed)
        }
    }

    /**
     * One takes the place of the other: the settings stay until the panel is on screen (#472), and nothing that waits for
     * them to close may open in between.
     */
    @Test
    fun theRowLeadsToTheAccount_neverWithBothOpenOrNone() = listOf(phone, windows[1]).forEach { window ->
        val accounts = AccountProbes()
        window.run(accounts = accounts) { app ->
            with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
            openSettings()
            accounts.firstSyncAllowedEver.clear()

            tapAccountRow()

            onNodeWithTag(AccountProbes.PANEL).assertExists()
            assertEquals(1, openWindows(), "$window")
            runOnIdle { checkNotNull(accounts.takeOverOfPanel)() }
            waitForIdle()
            assertEquals(0, openWindows(), "$window")
            assertEquals(emptyList(), accounts.firstSyncAllowedEver.filter { it }, "$window")
        }
    }

    /** Then Grades List has no menu, and the "?" of the calculators is gone. */
    @Test
    fun withoutScalesACalculatorStillHasTheGear() = phone.run(world = worldWithoutScales()) { app ->
        listOf(Destinations.GradeScaleCalculator, Destinations.WeightedGradeCalculator).forEach { tab ->
            with(app) { navigate { selectTab(tab) } }
            openSettings()
            assertOpen("$tab")
            with(app.systemKeys) { pressBack() }
        }
    }

    @Test
    fun theGearMovesBetweenScreenAndRail_whenTheSizeChanges() = phone.run { app ->
        with(app) {
            navigate { selectTab(Destinations.GradeScaleCalculator) }
            listOf(1280 to 800, 700 to 900, 400 to 900).forEach { (width, height) ->
                resizeWindow(width, height)
                assertEquals(1, gears(), "$width x $height")
            }
        }
    }

    @Test
    fun theWindowStaysOpen_whenTheTabOrTheSizeChanges() = phone.run { app ->
        with(app) {
            navigate { selectTab(Destinations.RubricsAndClasses) }
            openSettings()

            navigate { selectTab(Destinations.GradeScaleCalculator) }
            assertOpen("another tab")
            resizeWindow(1280, 800)
            assertOpen("a wide window")
            onNodeWithText(CLOSE).performClick()
            waitForIdle()

            assertEquals(0, openWindows())
        }
    }

    /** Android ends the process while the privacy policy shows in the browser. */
    @Test
    fun theWindowIsOpenAgain_afterTheProcessEnded() = phone.run { app ->
        with(app) {
            navigate { selectTab(Destinations.RubricsAndClasses) }
            openSettings()

            endProcessAndReopen()

            assertOpen("after the process ended")
        }
    }

    private companion object {
        const val ACCOUNT_AND_SYNC = "Account and sync"
        const val SCALE_MENU = "Grade scale options"
        const val PRIVACY_POLICY = "Privacy policy"
        const val CLOSE = "Close"
    }
}
