package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.utils.onPreviewTab
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

/**
 * "+ Add a student": mirrors the UIModel's query (the UIModel clears it after an add; this field follows and keeps
 * focus because it stays the same lazy item). Edits go out via snapshotFlow + drop(1) in the LabeledTextField order;
 * Enter / IME Done submits.
 */
@Composable
internal fun QuickAddField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    placeholder: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val textFieldState = rememberTextFieldState(initialText = query)
    val latestOnQueryChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(query) {
        if (textFieldState.text.toString() != query) textFieldState.setTextAndPlaceCursorAtEnd(query)
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .distinctUntilChanged()
            .drop(1)
            .collect { latestOnQueryChange(it) }
    }
    OutlinedTextField(
        state = textFieldState,
        modifier = modifier.fillMaxWidth().onPreviewTab().semantics { this.contentDescription = contentDescription },
        lineLimits = TextFieldLineLimits.SingleLine,
        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        placeholder = { Text(text = placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        onKeyboardAction = { onSubmit() },
        shape = RoundedCornerShape(4.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.rubricColors.raisedCard,
            focusedContainerColor = MaterialTheme.rubricColors.raisedCard,
        ),
        textStyle = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun QuickAddFieldPreview(darkTheme: Boolean, query: String) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        QuickAddField(
            query = query,
            onQueryChange = {},
            onSubmit = {},
            placeholder = "Add a student",
            contentDescription = "Add a student to 9b",
            modifier = Modifier.padding(8.dp),
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun QuickAddFieldEmptyLightPreview() = QuickAddFieldPreview(darkTheme = false, query = "")

@Preview(widthDp = 360)
@Composable
private fun QuickAddFieldTypedDarkPreview() = QuickAddFieldPreview(darkTheme = true, query = "So")
