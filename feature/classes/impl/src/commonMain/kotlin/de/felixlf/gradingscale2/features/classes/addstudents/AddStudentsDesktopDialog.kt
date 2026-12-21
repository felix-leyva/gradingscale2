package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsState
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsTab
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * Boards 62 / 63: header, the tabs, the visible tab in two columns, then Cancel + Add. The tab content takes only the
 * height it needs, up to what the window leaves, so a short paste keeps the dialog compact. In a window too short for
 * that, the content keeps its minimum (the 300 dp paste field, hint included, plus its label at the current text size) and
 * scrolls under the pinned header, tabs and footer, so every control stays reachable; its lists are bounded either
 * way, never nested unbounded in the scroll. The 40 dp tabs still take 48 dp of layout height (M3 minimum touch target), so the padding
 * above them is 4 dp and the gap below 12 dp, which looks like the canvas's 8 dp and 16 dp.
 */
@Composable
internal fun AddStudentsDesktopDialog(state: AddStudentsState, onCommand: (AddStudentsCommand) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        AddStudentsHeader(state = state, isDesktop = true, onClose = { onCommand(AddStudentsCommand.Close) })
        AddStudentsTabRow(
            tab = state.tab,
            isDesktop = true,
            onSelect = { onCommand(AddStudentsCommand.SelectTab(it)) },
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp),
        )
        BoxWithConstraints(modifier = Modifier.weight(1f, fill = false)) {
            val minContentHeight = PASTE_FIELD_MIN_HEIGHT + PASTE_TEXT_ALLOWANCE * LocalDensity.current.fontScale
            val contentMaxHeight = maxOf(maxHeight - CONTENT_VERTICAL_PADDING, minContentHeight)
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 16.dp),
            ) {
                val contentModifier = Modifier.heightIn(max = contentMaxHeight)
                when (state.tab) {
                    AddStudentsTab.TypeOrPaste -> PasteTabContent(state, onCommand, contentModifier)
                    AddStudentsTab.OtherClasses -> OtherClassesTabContent(state, onCommand, contentModifier)
                }
            }
        }
        AddStudentsFooter(
            state = state,
            isDesktop = true,
            onConfirm = { onCommand(AddStudentsCommand.Confirm) },
            onCancel = { onCommand(AddStudentsCommand.Close) },
        )
    }
}

/** The desktop paste field with its hint (canvas min-height 300 px), kept in short windows too. */
private val PASTE_FIELD_MIN_HEIGHT = 300.dp

/** The label line above the field (20 dp) and its 6 dp gap at 100 % text; grows with the font scale. */
private val PASTE_TEXT_ALLOWANCE = 26.dp

/** The 12 dp above and 16 dp below the tab content. */
private val CONTENT_VERTICAL_PADDING = 28.dp

@Composable
private fun AddStudentsDesktopDialogPreview(darkTheme: Boolean, state: AddStudentsState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        AddStudentsDesktopDialog(state = state, onCommand = {})
    }
}

@Preview(widthDp = 860, heightDp = 700)
@Composable
private fun AddStudentsDesktopDialogBoard62Preview() = AddStudentsDesktopDialogPreview(
    darkTheme = false,
    state = AddStudentsPreviewData.board54,
)

@Preview(widthDp = 860, heightDp = 700)
@Composable
private fun AddStudentsDesktopDialogBoard63Preview() = AddStudentsDesktopDialogPreview(
    darkTheme = false,
    state = AddStudentsPreviewData.board63,
)

@Preview(widthDp = 860, heightDp = 700)
@Composable
private fun AddStudentsDesktopDialogEmptyDarkPreview() = AddStudentsDesktopDialogPreview(
    darkTheme = true,
    state = AddStudentsPreviewData.emptyPaste,
)

@Preview(widthDp = 860, heightDp = 700)
@Composable
private fun AddStudentsDesktopDialogAddingPreview() = AddStudentsDesktopDialogPreview(
    darkTheme = false,
    state = AddStudentsPreviewData.addingOther,
)

@Preview(widthDp = 860, heightDp = 700)
@Composable
private fun AddStudentsDesktopDialogManyClassesPreview() = AddStudentsDesktopDialogPreview(
    darkTheme = false,
    state = AddStudentsPreviewData.manyClasses,
)
