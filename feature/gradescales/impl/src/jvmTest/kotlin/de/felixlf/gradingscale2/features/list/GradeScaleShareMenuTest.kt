package de.felixlf.gradingscale2.features.list

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.features.list.components.DialogActionsMenu
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

private const val SHARE = "Share a copy…"

/** Nothing about sharing may show in a build without a server for shared items. */
@OptIn(ExperimentalTestApi::class)
class GradeScaleShareMenuTest {
    private val actions = mutableListOf<GradeScaleListDialogCommand>()
    private val shared: List<GradeScaleListDialogCommand> = listOf(GradeScaleListDialogCommand.Share("scale"))

    @Test
    fun menu_offersSharingTheScale() = runComposeUiTest {
        setContent { AppTheme { DialogActionsMenu(gradeScaleId = "scale", canShare = true, onAction = { actions += it }) } }
        onNodeWithContentDescription("Grade scale options").performClick()
        waitForIdle()
        onNodeWithText(SHARE).performClick()

        assertEquals(shared, actions.toList())
    }

    @Test
    fun menu_withoutSharing_hasNoSuchItem() = runComposeUiTest {
        setContent { AppTheme { DialogActionsMenu(gradeScaleId = "scale") } }
        onNodeWithContentDescription("Grade scale options").performClick()
        waitForIdle()

        onNodeWithText(SHARE).assertDoesNotExist()
    }

    @Test
    fun wideRow_hasAShareButton_onlyWithSharing() = runComposeUiTest {
        setContent { AppTheme { DialogActionsMenu("scale", isExtended = true, canShare = true, onAction = { actions += it }) } }
        onNodeWithContentDescription(SHARE).performClick()

        assertEquals(shared, actions.toList())
    }

    @Test
    fun wideRow_withoutSharing_hasNoShareButton() = runComposeUiTest {
        setContent { AppTheme { DialogActionsMenu("scale", isExtended = true) } }

        onNodeWithContentDescription(SHARE).assertDoesNotExist()
    }
}
