package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_working
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Takes the place of the label of the button whose call is running. */
@Composable
internal fun WorkingIndicator() {
    val working = stringResource(Res.string.account_working)
    CircularProgressIndicator(
        modifier = Modifier.size(20.dp).semantics { contentDescription = working },
        strokeWidth = 2.dp,
    )
}

@Preview
@Composable
private fun WorkingIndicatorPreview() = AppTheme(darkTheme = false) {
    Surface { WorkingIndicator() }
}
