package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.theme.AppTheme

@Composable
internal fun LinkButton(text: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Text(text = text, textAlign = TextAlign.Center)
    }
}

@Preview
@Composable
private fun LinkButtonPreview() = AppTheme(darkTheme = false) {
    Surface { LinkButton(text = "Forgot password?", enabled = true, onClick = {}) }
}
