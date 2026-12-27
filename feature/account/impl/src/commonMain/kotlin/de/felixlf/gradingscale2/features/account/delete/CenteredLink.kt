package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.features.account.signin.LinkButton
import de.felixlf.gradingscale2.theme.AppTheme

/** A way out below the buttons. */
@Composable
internal fun CenteredLink(text: String, enabled: Boolean, onClick: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        LinkButton(text = text, enabled = enabled, onClick = onClick)
    }
}

@Preview(widthDp = 390)
@Composable
private fun CenteredLinkPreview() = AppTheme(darkTheme = false) { Surface { CenteredLink("Cancel", enabled = true, onClick = {}) } }
