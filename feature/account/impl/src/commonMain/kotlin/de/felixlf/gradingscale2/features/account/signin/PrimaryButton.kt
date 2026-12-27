package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_working
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The one filled button of a step; while a call runs it shows the progress and takes no taps. */
@Composable
internal fun PrimaryButton(text: String, isBusy: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !isBusy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        if (isBusy) {
            val working = stringResource(Res.string.account_working)
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp).semantics { contentDescription = working },
                strokeWidth = 2.dp,
            )
        } else {
            Text(text = text, textAlign = TextAlign.Center)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun PrimaryButtonBusyPreview() = AppTheme(darkTheme = false) {
    Surface { PrimaryButton(text = "Sign in", isBusy = true, onClick = {}) }
}
