package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.LocalHazeState
import de.felixlf.gradingscale2.theme.transparentHaze
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.ui.tooling.preview.Preview


@OptIn(ExperimentalMaterial3Api::class, ExperimentalHazeMaterialsApi::class)
@Composable
fun DropboxSelector(
    elements: ImmutableList<String>,
    selectedElement: String?,
    onSelectElement: (String) -> Unit,
    modifier: Modifier = Modifier,
    defaultText: String? = null,
    label: String? = null,
    textStyle: TextStyle = MaterialTheme.typography.titleSmall.copy(color = MaterialTheme.colorScheme.onSurface),
    labelMaxLines: Int = Int.MAX_VALUE,
    /** For a dropdown in one row with [CalculatorTextField]s: makes it as high as they are. */
    keepStandardHeight: Boolean = false,
    /**
     * For a caller that gives the width, with a label that may wrap: the field takes that width and no height limit.
     * Else the limit is the room beside the field in the window, and a field higher than it never settles (#419).
     */
    fillWidth: Boolean = false,
) {
    var expandedDropdown by remember { mutableStateOf(false) }
    val textFieldState = rememberTextFieldState(defaultText ?: selectedElement ?: "")

    LaunchedEffect(selectedElement) {
        selectedElement?.let(textFieldState::setTextAndPlaceCursorAtEnd)
    }

    ExposedDropdownMenuBox(
        modifier = modifier,
        expanded = expandedDropdown,
        onExpandedChange = { expandedDropdown = !expandedDropdown },
    ) {
        CalculatorTextField(
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.exposedDropdownSize()),
            state = textFieldState,
            label = label,
            labelMaxLines = labelMaxLines,
            readOnly = true,
            selectAllOnFocus = false,
            keyboardOptions = KeyboardOptions.Default,
            textStyle = textStyle,
            interactionSource = remember { MutableInteractionSource() },
            keepStandardHeight = keepStandardHeight,
        )
        ExposedDropdownMenu(
            modifier = Modifier.hazeEffect(
                LocalHazeState.current,
                transparentHaze(MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)),
            ),
            expanded = expandedDropdown,
            onDismissRequest = { expandedDropdown = false },
            matchTextFieldWidth = false,
        ) {
            elements.forEach { string ->
                DropdownMenuItem(
                    onClick = {
                        expandedDropdown = false
                        onSelectElement(string)
                    },
                    text = {
                        Text(text = string, style = textStyle)
                    },
                    colors = MenuDefaults.itemColors(), // You might want to customize item colors if the new background clashes
                )
                HorizontalDivider() // Consider if this divider is still needed or if its color needs adjustment
            }
        }
    }
}

@Preview
@Composable
private fun DropboxSelectorPreview() = AppTheme {
    DropboxSelector(
        elements = listOf("Element 1", "Element 2").toImmutableList(),
        selectedElement = "Element 1",
        onSelectElement = {},
        label = "Label",
        defaultText = "Select an element",
    )
}
