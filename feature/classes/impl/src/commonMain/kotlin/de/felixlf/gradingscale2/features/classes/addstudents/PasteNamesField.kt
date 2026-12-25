package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_hint
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_label
import de.felixlf.gradingscale2.core.ui.resources.classes_paste_placeholder
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.keepAboveKeyboard
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import org.jetbrains.compose.resources.stringResource

private const val PHONE_MIN_LINES = 4
private const val PHONE_MAX_LINES = 8

/**
 * "Names, one per line". One-way (plan §8): [initialText] seeds the field once and every other text goes out. That
 * includes a text the system restored after it stopped the app: the UIModel starts empty then, and without it the names
 * would be on screen with no preview and a disabled button. Nothing is pushed back, because the UIModel never changes
 * the text while the window is open and a state that lags a frame behind would otherwise reset a multi-line edit and
 * jump the caret. The phone field shows 4–8 lines and then scrolls, so the preview stays reachable after a long paste;
 * the desktop field starts at 300 dp, hint included, and grows. The hint is the M3 supporting text, so it is always laid
 * out with the field (however long the paste) and read out with it (plan §8: the box itself is about 264 dp on desktop).
 */
@Composable
internal fun PasteNamesField(
    initialText: String,
    onTextChange: (String) -> Unit,
    isDesktop: Boolean,
    readOnly: Boolean,
    modifier: Modifier = Modifier,
) {
    val textFieldState = rememberTextFieldState(initialText = initialText)
    val latestOnTextChange by rememberUpdatedState(onTextChange)
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .dropWhile { it == initialText }
            .distinctUntilChanged()
            .collect { latestOnTextChange(it) }
    }
    val label = stringResource(Res.string.classes_paste_label)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        OutlinedTextField(
            state = textFieldState,
            modifier = Modifier
                .fillMaxWidth()
                .keepAboveKeyboard()
                .then(if (isDesktop) Modifier.heightIn(min = 300.dp) else Modifier)
                .semantics { contentDescription = label },
            readOnly = readOnly,
            lineLimits = if (isDesktop) {
                TextFieldLineLimits.MultiLine()
            } else {
                TextFieldLineLimits.MultiLine(minHeightInLines = PHONE_MIN_LINES, maxHeightInLines = PHONE_MAX_LINES)
            },
            placeholder = {
                Text(
                    text = stringResource(Res.string.classes_paste_placeholder),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            shape = RoundedCornerShape(4.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.rubricColors.raisedCard,
                focusedContainerColor = MaterialTheme.rubricColors.raisedCard,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            ),
            textStyle = MaterialTheme.typography.bodyLarge,
            supportingText = { Text(text = stringResource(Res.string.classes_paste_hint)) },
        )
    }
}

@Composable
private fun PasteNamesFieldPreview(darkTheme: Boolean, text: String, isDesktop: Boolean = false) = AppTheme(darkTheme = darkTheme) {
    Surface(color = if (isDesktop) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow) {
        PasteNamesField(text, {}, isDesktop = isDesktop, readOnly = false, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 360)
@Composable
private fun PasteNamesFieldFilledLightPreview() = PasteNamesFieldPreview(darkTheme = false, text = AddStudentsPreviewData.BOARD_PASTE)

@Preview(widthDp = 360)
@Composable
private fun PasteNamesFieldEmptyDarkPreview() = PasteNamesFieldPreview(darkTheme = true, text = "")

@Preview(widthDp = 420)
@Composable
private fun PasteNamesFieldDesktopPreview() = PasteNamesFieldPreview(
    darkTheme = false,
    text = AddStudentsPreviewData.BOARD_PASTE,
    isDesktop = true,
)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PasteNamesFieldHugePreview() = PasteNamesFieldPreview(darkTheme = false, text = AddStudentsPreviewData.BOARD_PASTE)
