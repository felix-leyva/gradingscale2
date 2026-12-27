package de.felixlf.gradingscale2.uicomponents.sharing

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.share_contact
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The contact address the stores ask for, wherever public content is shared or reported. Selectable, to copy it. */
@Composable
fun SharingContactLine(modifier: Modifier = Modifier) {
    SelectionContainer(modifier = modifier) {
        Text(
            text = stringResource(Res.string.share_contact, SharingContact.EMAIL),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun SharingContactLinePreview() = AppTheme(darkTheme = false) {
    Surface { SharingContactLine() }
}
