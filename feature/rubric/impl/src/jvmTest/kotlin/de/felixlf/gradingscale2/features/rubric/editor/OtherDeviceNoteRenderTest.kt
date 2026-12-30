package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.entities.features.rubric.editor.OtherDeviceNote
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeState
import de.felixlf.gradingscale2.features.rubric.components.PendingUndos
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlinx.collections.immutable.persistentSetOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The open editor with its note about another device (screens v1 08, v2 17). PNGs only when PREVIEW_OUTPUT_DIR is set. */
@OptIn(ExperimentalTestApi::class)
class OtherDeviceNoteRenderTest {
    private val updated = OtherDeviceNote(
        deviceName = "Windows",
        parts = persistentSetOf(RubricPart.Criteria),
        isCombined = false,
        noticeIds = persistentSetOf(3L),
    )
    private val combined = OtherDeviceNote(
        deviceName = "Pixel 8",
        parts = persistentSetOf(RubricPart.Descriptors, RubricPart.Name, RubricPart.Criteria),
        isCombined = true,
        noticeIds = persistentSetOf(),
    )
    private val pending = PendingUndos()
    private val confirmed = mutableListOf<OtherDeviceNote>()

    @Test
    fun theNoteNamesTheParts_inTheOrderOfTheScreen_andOkConfirmsIt() = runDesktopComposeUiTest(width = 400, height = 900) {
        setContent { Editor(CriteriaTreeLayout.Phone, combined) }
        waitUntilExactlyOneExists(hasText("Combined with changes from Pixel 8: name, criteria, descriptors."))

        onNodeWithText("OK").performClick()
        waitForIdle()

        assertEquals(listOf(combined), confirmed)
        assertNull(pending.note)
    }

    @Test
    fun withoutAKnownDevice_itSaysAnotherDevice() = runDesktopComposeUiTest(width = 400, height = 900) {
        setContent { Editor(CriteriaTreeLayout.Phone, updated.copy(deviceName = null)) }

        waitUntilExactlyOneExists(hasText("Updated from another device: criteria."))
    }

    @Test
    fun withTheLargestTextOnTheSmallestPhone_itIsThereWithItsButton() = runDesktopComposeUiTest(width = 320, height = 640) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 2f)) { Editor(CriteriaTreeLayout.Phone, combined) }
        }

        waitUntilExactlyOneExists(hasText("Combined with changes from Pixel 8", substring = true))
        onNodeWithText("OK").assertIsDisplayed()
    }

    @Test
    fun render() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "other-device-note") {
            listOf(false, true).forEach { dark ->
                val theme = if (dark) "dark" else "light"
                mapOf("updated" to updated, "combined" to combined).forEach { (name, note) ->
                    render(PreviewRenderConfig("editor-$name-phone-$theme.png", widthDp = 390, heightDp = 760, density = 1.5f)) {
                        Editor(CriteriaTreeLayout.Phone, note, dark)
                    }
                    render(PreviewRenderConfig("editor-$name-desktop-$theme.png", widthDp = 1152, heightDp = 700, density = 1f)) {
                        Editor(CriteriaTreeLayout.Desktop, note, dark)
                    }
                    val small = "editor-$name-320-200-$theme.png"
                    render(PreviewRenderConfig(small, widthDp = 320, heightDp = 640, density = 1.5f, fontScale = 2f)) {
                        Editor(CriteriaTreeLayout.Phone, note, dark)
                    }
                }
            }
        }
    }

    @Composable
    private fun Editor(layout: CriteriaTreeLayout, note: OtherDeviceNote, dark: Boolean = false) = AppTheme(darkTheme = dark) {
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        LaunchedEffect(note) {
            pending.note = null
            OtherDeviceNoteSnackbar(snackbarHostState, scope, pending, confirmed::add).add(note)
        }
        val state = EditRubricPreviewData.state()
        EditRubricContent(
            uiState = state,
            layout = layout,
            isDescriptorMode = false,
            isEditingDescriptors = false,
            openCriterionId = null,
            isScalePickerOpen = false,
            canUseForEvaluation = state.canUseForEvaluation,
            callbacks = EditRubricCallbacks(),
            snackbarHostState = snackbarHostState,
            treeState = remember { CriteriaTreeState() },
        )
    }
}
