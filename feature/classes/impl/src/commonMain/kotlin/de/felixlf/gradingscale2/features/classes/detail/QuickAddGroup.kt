package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.InnerSegment
import de.felixlf.gradingscale2.features.classes.components.SegmentPosition
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * The phone quick add at the end of the Students card: field, suggestions with the new-student row, hint. The field
 * stays the same composable while suggestions come and go, so it keeps its focus. While the teacher types, the whole
 * group scrolls into view: on its own the list only follows the cursor, and the suggestions open below it, behind the
 * keyboard.
 */
@Composable
internal fun QuickAddGroup(uiState: ClassUIState, onCommand: (ClassCommand) -> Unit, modifier: Modifier = Modifier) {
    val showsSuggestions = uiState.quickAdd.showsSuggestions
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var isFocused by remember { mutableStateOf(false) }
    val fieldFocus = remember { FocusRequester() }
    // The height is a key because the new rows have a place to scroll to only once they are measured.
    var groupHeight by remember { mutableIntStateOf(0) }
    LaunchedEffect(uiState.quickAdd.query, groupHeight) {
        if (isFocused && showsSuggestions) bringIntoViewRequester.bringIntoView()
    }
    Column(
        modifier = modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .onFocusChanged { isFocused = it.hasFocus }
            .onSizeChanged { groupHeight = it.height },
    ) {
        InnerSegment(innerPosition = SegmentPosition.Middle, showsDivider = true) {
            ClassQuickAddField(
                uiState,
                onCommand,
                isDesktop = false,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp).focusRequester(fieldFocus),
            )
        }
        if (showsSuggestions) {
            // The suggestions and the new-student row are one "Suggestions" group for accessibility (AC-8).
            InnerSegment(innerPosition = SegmentPosition.Middle, showsDivider = false) {
                QuickAddSuggestions(
                    uiState = uiState,
                    onCommand = onCommand,
                    fieldFocus = fieldFocus,
                    rowModifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
        InnerSegment(innerPosition = SegmentPosition.Bottom, showsDivider = false, outerPosition = SegmentPosition.Bottom) {
            QuickAddHintText(
                hint = uiState.quickAdd.hint,
                isDesktop = false,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun QuickAddGroupPreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        QuickAddGroup(uiState = uiState, onCommand = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 360)
@Composable
private fun QuickAddGroupLightPreview() = QuickAddGroupPreview(darkTheme = false, uiState = ClassesPreviewData.quickAddSo)

@Preview(widthDp = 360)
@Composable
private fun QuickAddGroupDarkPreview() = QuickAddGroupPreview(darkTheme = true, uiState = ClassesPreviewData.classNineB)
