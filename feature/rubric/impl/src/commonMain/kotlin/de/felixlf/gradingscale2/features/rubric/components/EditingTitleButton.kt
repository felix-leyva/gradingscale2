package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/** Material dims a disabled button to 38 %, which is hard to read on the dark title. */
private const val DISABLED_ALPHA = 0.6f
private const val DISABLED_CONTAINER_ALPHA = 0.12f

/** A 40 dp button on the coloured title of the editor and the wizard, where the usual button colours disappear. */
@Composable
internal fun EditingTitleButton(text: String, onClick: () -> Unit, isFilled: Boolean, enabled: Boolean = true) {
    val colors = MaterialTheme.rubricColors.editing
    val modifier = Modifier.heightIn(min = 40.dp)
    val disabledContent = colors.onContainer.copy(alpha = DISABLED_ALPHA)
    if (isFilled) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.selected,
                contentColor = colors.onSelected,
                disabledContainerColor = colors.onContainer.copy(alpha = DISABLED_CONTAINER_ALPHA),
                disabledContentColor = disabledContent,
            ),
        ) { Text(text) }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onContainer, disabledContentColor = disabledContent),
            border = BorderStroke(1.dp, if (enabled) colors.onContainer else disabledContent),
        ) { Text(text) }
    }
}

@Composable
private fun EditingTitleButtonPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.editing.container) {
        Row {
            listOf(true, false).forEach { enabled ->
                EditingTitleButton("Duplicate", onClick = {}, isFilled = false, enabled = enabled)
                EditingTitleButton("Use for an evaluation", onClick = {}, isFilled = true, enabled = enabled)
            }
        }
    }
}

@Preview
@Composable
private fun EditingTitleButtonLightPreview() = EditingTitleButtonPreview(darkTheme = false)

@Preview
@Composable
private fun EditingTitleButtonDarkPreview() = EditingTitleButtonPreview(darkTheme = true)
