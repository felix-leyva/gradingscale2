package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.delete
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.keepAboveKeyboard
import de.felixlf.gradingscale2.utils.onPreviewTab
import de.felixlf.gradingscale2.utils.rememberSyncedTextFieldState

/**
 * "+ Add a student": mirrors the UIModel's query (the UIModel clears it when it accepts an add; this field follows and
 * keeps focus because it stays in the same lazy item). Enter / IME Done submits. Letters it has not sent yet go first, because
 * a fast Enter would add "Paul" instead of "Paula". Text it has sent is not repeated: a second Enter or the text state's
 * own late report right after the add would bring the added name back. Empty text is always sent: it brings no name back,
 * and a late empty [query] must not swallow the user's own delete. [clearCount] tells of a clear that [query] cannot
 * show: the same text was cleared and typed or put back between two compositions. A key can also beat the field to the
 * clear and land behind the submitted name; those letters are the next name, so the submitted part is cut off, unless
 * the field showed that the Enter added nobody (text typed on without a clear).
 */
@Composable
internal fun QuickAddField(
    query: String,
    clearCount: Int,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    placeholder: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    var sentText by remember { mutableStateOf(query) }
    var submittedText by remember { mutableStateOf("") }
    var clearCountAtSubmit by remember { mutableIntStateOf(clearCount) }
    val send = { text: String ->
        sentText = text
        onQueryChange(text)
    }
    val textFieldState = rememberSyncedTextFieldState(query, { if (it.isEmpty() || it != sentText) send(it) })
    // After the field's own effect: once it has followed the clear, the same name typed again is new text.
    LaunchedEffect(query) { if (query.isEmpty()) sentText = query }
    // Longer text without a clear: that Enter added nobody, so a later clear must not cut its name off.
    LaunchedEffect(query) {
        val isLonger = query != submittedText && query.startsWith(submittedText)
        if (isLonger && clearCount == clearCountAtSubmit) submittedText = ""
    }
    // Text other than the sent one was typed since the add and stays.
    LaunchedEffect(clearCount) {
        val text = textFieldState.text.toString()
        if (query.isEmpty() && text == sentText) {
            textFieldState.clearText()
        } else if (submittedText.isNotEmpty() && text != submittedText && text.startsWith(submittedText)) {
            textFieldState.edit { delete(0, submittedText.length) }
        }
        submittedText = ""
    }
    OutlinedTextField(
        state = textFieldState,
        modifier = modifier
            .fillMaxWidth()
            .keepAboveKeyboard()
            .onPreviewTab()
            .semantics { this.contentDescription = contentDescription },
        lineLimits = TextFieldLineLimits.SingleLine,
        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        placeholder = { Text(text = placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        onKeyboardAction = {
            val text = textFieldState.text.toString()
            if (text != sentText) send(text)
            submittedText = text
            clearCountAtSubmit = clearCount
            onSubmit()
        },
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
            clearCount = 0,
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
