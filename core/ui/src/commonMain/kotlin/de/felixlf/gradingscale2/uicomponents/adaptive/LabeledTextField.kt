package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_group_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_group_placeholder
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_name_label
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.utils.onPreviewTab
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource

/**
 * Single-line labelled input owning its TextFieldState (CriterionNameField pattern): external values are pushed in,
 * edits go out via snapshotFlow + drop(1), so a late UIState echo can never move the cursor while typing.
 */
@Composable
fun LabeledTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    missingPlaceholder: String? = null,
    placeholder: String? = null,
    containerColor: Color = Color.Transparent,
) {
    val textFieldState = rememberTextFieldState(initialText = value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (textFieldState.text.toString() != value) textFieldState.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .distinctUntilChanged()
            .drop(1)
            .collect { latestOnValueChange(it) }
    }
    LabeledTextFieldContent(
        state = textFieldState,
        label = label,
        missingPlaceholder = missingPlaceholder,
        placeholder = placeholder,
        modifier = modifier,
        containerColor = containerColor,
    )
}

/**
 * Label above an outlined field, as on the boards; [missingPlaceholder] marks a blank value in error colours.
 * [placeholder] is a neutral hint (onSurfaceVariant) for an empty field, e.g. "e.g. 9b"; [missingPlaceholder] wins when
 * both are set, because a missing value matters more than a hint. [containerColor] fills the field (transparent by
 * default, as on the rubric boards; the classes boards put the name on a raised white card).
 */
@Composable
fun LabeledTextFieldContent(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    missingPlaceholder: String? = null,
    placeholder: String? = null,
    containerColor: Color = Color.Transparent,
) {
    val isMissing = missingPlaceholder != null && state.text.isBlank()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            state = state,
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewTab()
                .semantics { missingPlaceholder?.takeIf { isMissing }?.let { error(it) } },
            lineLimits = TextFieldLineLimits.SingleLine,
            isError = isMissing,
            placeholder = fieldPlaceholder(missingPlaceholder, placeholder),
            colors = OutlinedTextFieldDefaults.colors(
                errorBorderColor = MaterialTheme.colorScheme.error,
                errorCursorColor = MaterialTheme.colorScheme.primary,
                focusedContainerColor = containerColor,
                unfocusedContainerColor = containerColor,
                errorContainerColor = containerColor,
                disabledContainerColor = containerColor,
            ),
            textStyle = MaterialTheme.typography.bodyLarge,
        )
    }
}

private fun fieldPlaceholder(missingPlaceholder: String?, placeholder: String?): (@Composable () -> Unit)? = when {
    missingPlaceholder != null -> {
        { Text(text = missingPlaceholder, color = MaterialTheme.colorScheme.error) }
    }
    placeholder != null -> {
        { Text(text = placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    else -> null
}

@Composable
private fun LabeledTextFieldPreview(darkTheme: Boolean, text: String) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        LabeledTextFieldContent(
            state = rememberTextFieldState(text),
            label = stringResource(Res.string.rubric_wizard_name_label),
            missingPlaceholder = stringResource(Res.string.rubric_criteria_name_missing),
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun LabeledTextFieldFilledLightPreview() = LabeledTextFieldPreview(darkTheme = false, text = "Oral exam, year 9")

@Preview(widthDp = 390)
@Composable
private fun LabeledTextFieldMissingDarkPreview() = LabeledTextFieldPreview(darkTheme = true, text = "")

@Preview(widthDp = 390)
@Composable
private fun LabeledTextFieldNeutralPlaceholderLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.background) {
        LabeledTextFieldContent(
            state = rememberTextFieldState(""),
            label = stringResource(Res.string.rubric_evaluation_group_label),
            placeholder = stringResource(Res.string.rubric_evaluation_group_placeholder),
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun LabeledTextFieldNeutralPlaceholderDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.background) {
        LabeledTextFieldContent(
            state = rememberTextFieldState(""),
            label = stringResource(Res.string.rubric_evaluation_group_label),
            placeholder = stringResource(Res.string.rubric_evaluation_group_placeholder),
            modifier = Modifier.padding(16.dp),
        )
    }
}
