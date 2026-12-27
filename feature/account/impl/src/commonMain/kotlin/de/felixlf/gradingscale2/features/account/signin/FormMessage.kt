package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.theme.AppTheme

/** An answer to a tap that belongs to no field; a screen reader announces it when it appears. */
@Composable
internal fun FormMessage(text: String, isError: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Preview(widthDp = 390)
@Composable
private fun FormMessagePreview() = AppTheme(darkTheme = false) {
    Surface { FormMessage(text = "No internet connection. Check it and try again.", isError = true) }
}
