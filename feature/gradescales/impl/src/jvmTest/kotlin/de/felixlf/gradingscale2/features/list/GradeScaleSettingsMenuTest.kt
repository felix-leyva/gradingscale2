package de.felixlf.gradingscale2.features.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.features.list.components.DialogActionsMenu
import de.felixlf.gradingscale2.features.list.components.GradeScaleListHeader
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SETTINGS = "Settings"
private const val MENU = "Grade scale options"
private const val DELETE = "Delete Grade Scale"
private const val HELP = "Help"

/** Where no navigation rail has the gear, the actions of a scale end with the settings (#396). */
@OptIn(ExperimentalTestApi::class)
class GradeScaleSettingsMenuTest {
    private val actions = mutableListOf<GradeScaleListDialogCommand>()
    private var openedSettings = 0

    private fun ComposeUiTest.show(isExtended: Boolean, onOpenSettings: (() -> Unit)?) = setContent {
        AppTheme {
            Column {
                DialogActionsMenu(
                    gradeScaleId = "scale",
                    isExtended = isExtended,
                    canShare = true,
                    onOpenSettings = onOpenSettings,
                    onAction = { actions += it },
                )
            }
        }
    }

    private fun ComposeUiTest.openMenu() {
        onNodeWithContentDescription(MENU).performClick()
        waitForIdle()
    }

    @Test
    fun menu_endsWithTheSettings() = runComposeUiTest {
        show(isExtended = false, onOpenSettings = { openedSettings++ })
        openMenu()

        val lowest = onAllNodes(hasClickAction()).let { items ->
            List(items.fetchSemanticsNodes().size) { items[it].getUnclippedBoundsInRoot().bottom }.max()
        }
        assertEquals(lowest, onNodeWithText(SETTINGS).getUnclippedBoundsInRoot().bottom)
        onNodeWithText(DELETE).assertExists()
    }

    @Test
    fun menu_closesAndOpensTheSettingsOnce() = runComposeUiTest {
        show(isExtended = false, onOpenSettings = { openedSettings++ })
        openMenu()
        onNodeWithText(SETTINGS).performClick()
        waitForIdle()

        assertEquals(1, openedSettings)
        assertEquals(emptyList(), actions.toList())
        onAllNodes(isPopup()).fetchSemanticsNodes().let { assertEquals(0, it.size) }
    }

    @Test
    fun wideRow_endsWithTheSettings() = runComposeUiTest {
        show(isExtended = true, onOpenSettings = { openedSettings++ })
        val settings = onNodeWithContentDescription(SETTINGS)
        settings.performClick()

        assertEquals(1, openedSettings)
        assertEquals(emptyList(), actions.toList())
        val delete = onNodeWithContentDescription(DELETE).getUnclippedBoundsInRoot()
        assertEquals(true, settings.getUnclippedBoundsInRoot().left >= delete.right)
    }

    @Test
    fun withARail_neitherMenuNorRowHasThem() {
        runComposeUiTest {
            show(isExtended = false, onOpenSettings = null)
            openMenu()

            onNodeWithText(DELETE).assertExists()
            onNodeWithText(SETTINGS).assertDoesNotExist()
        }
        runComposeUiTest {
            show(isExtended = true, onOpenSettings = null)

            onNodeWithContentDescription(DELETE).assertExists()
            onNodeWithContentDescription(SETTINGS).assertDoesNotExist()
        }
    }

    private fun ComposeUiTest.showHeader(
        chosenId: String?,
        isListPaneVisible: Boolean = false,
        hasScales: Boolean = true,
        onOpenSettings: (() -> Unit)? = { openedSettings++ },
    ) = setContent {
        AppTheme {
            GradeScaleListHeader(
                isListPaneVisible = isListPaneVisible,
                gradeScaleItems = if (hasScales) persistentListOf(GradeScaleNameAndId("Letter grades", "scale")) else persistentListOf(),
                selectedGradeScaleId = chosenId,
                selectedGradeScaleName = "",
                totalPointsState = TextFieldState("10"),
                isGridView = false,
                onToggleViewMode = {},
                onSelectGradeScaleId = {},
                onOpenDialog = {},
                onOpenSettings = onOpenSettings,
            )
        }
    }

    /** A new device starts on this screen, with no scale chosen. Beside the dropdown the gear would cut its label. */
    @Test
    fun withoutAChosenScale_theGearStandsBesideTheHelp() {
        runComposeUiTest {
            showHeader(chosenId = "scale")
            onNodeWithContentDescription(MENU).assertExists()
            onNodeWithContentDescription(SETTINGS).assertDoesNotExist()
        }
        runComposeUiTest {
            showHeader(chosenId = null)
            onNodeWithContentDescription(MENU).assertDoesNotExist()
            val gear = onNodeWithContentDescription(SETTINGS)
            val help = onNodeWithContentDescription(HELP).getUnclippedBoundsInRoot()
            assertEquals(help.top, gear.getUnclippedBoundsInRoot().top)
            assertTrue(gear.getUnclippedBoundsInRoot().left >= help.right)

            gear.performClick()
            assertEquals(1, openedSettings)
        }
    }

    /** A half-folded tablet has the list pane but no rail. */
    @Test
    fun withoutAChosenScale_theWideHeaderHasTheGearToo() = runComposeUiTest {
        showHeader(chosenId = null, isListPaneVisible = true)

        onNodeWithContentDescription(DELETE).assertDoesNotExist()
        onNodeWithContentDescription(SETTINGS).performClick()
        assertEquals(1, openedSettings)
    }

    @Test
    fun withoutAChosenScale_noGearShowsBesideARailOrWhileTheScalesLoad() {
        runComposeUiTest {
            showHeader(chosenId = null, onOpenSettings = null)
            onNodeWithContentDescription(SETTINGS).assertDoesNotExist()
        }
        runComposeUiTest {
            showHeader(chosenId = null, hasScales = false)
            onNodeWithContentDescription(SETTINGS).assertDoesNotExist()
        }
    }
}
