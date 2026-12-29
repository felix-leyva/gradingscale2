package de.felixlf.gradingscale2.uicomponents.sharing

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.share_contact
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.AppContact
import org.jetbrains.compose.resources.stringResource

private val MIN_EMAIL_SIZE = 8.sp

/** The contact address the stores ask for, wherever public content is shared or reported. Selectable, to copy it. */
@Composable
fun SharingContactLine(modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodySmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    SelectionContainer(modifier = modifier) {
        Column {
            Text(text = stringResource(Res.string.share_contact), style = style, color = color)
            // On its own line and shrunk to fit with large text: an address broken inside a word reads as two.
            Text(
                text = AppContact.EMAIL,
                style = style,
                color = color,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = MIN_EMAIL_SIZE, maxFontSize = style.fontSize),
            )
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun SharingContactLinePreview() = AppTheme(darkTheme = false) {
    Surface { SharingContactLine() }
}
