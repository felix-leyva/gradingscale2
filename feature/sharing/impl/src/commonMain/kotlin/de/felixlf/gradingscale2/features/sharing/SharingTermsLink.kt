package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.Preview
import arrow.core.Either
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.content_language
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The page every release with sharing relies on: the web app has to be published with it first. */
internal const val SHARING_TERMS_URL = "https://gradingscale2.web.app/sharing-terms.html"

/** Internal on purpose: only the sharing windows show it, and a build without sharing opens none of them (#225). */
@Composable
internal fun SharingTermsLink(part: SharingTermsPart, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val address = "$SHARING_TERMS_URL#${part.anchor}${stringResource(Res.string.content_language)}"
    // A device with nothing to open a link with throws; the tap then does nothing instead of crashing.
    TextButton(
        onClick = { Either.catch { uriHandler.openUri(address) } },
        modifier = modifier,
        // The usual pill cuts off the corners of a link that large text breaks into three lines.
        shape = MaterialTheme.shapes.small,
    ) {
        Text(stringResource(part.text))
    }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SharingTermsLinkPreview() = AppTheme(darkTheme = false) {
    Surface { Column { SharingTermsPart.entries.forEach { SharingTermsLink(it) } } }
}
