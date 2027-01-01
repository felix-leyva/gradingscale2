package de.felixlf.gradingscale2.features.account.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.Preview
import arrow.core.Either
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_student_terms
import de.felixlf.gradingscale2.core.ui.resources.content_language
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Installed apps keep the address: the web app has to be published with the page before they are. */
internal const val STUDENT_DATA_TERMS_URL = "https://gradingscale2.web.app/student-data-terms.html"

/** Opens the terms for students' data (#476) in the language of the app. */
@Composable
internal fun rememberOpenStudentDataTerms(): () -> Unit {
    val uriHandler = LocalUriHandler.current
    val address = "$STUDENT_DATA_TERMS_URL#${stringResource(Res.string.content_language)}"
    // A device with nothing to open a link with throws; the tap then does nothing instead of crashing.
    return remember(uriHandler, address) { { Either.catch { uriHandler.openUri(address) } } }
}

@Composable
internal fun StudentDataTermsLink(modifier: Modifier = Modifier) {
    TextButton(
        onClick = rememberOpenStudentDataTerms(),
        modifier = modifier,
        // The usual pill cuts off the corners of a link that large text breaks into three lines.
        shape = MaterialTheme.shapes.small,
    ) {
        Text(stringResource(Res.string.account_student_terms))
    }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun StudentDataTermsLinkPreview() = AppTheme(darkTheme = false) {
    Surface { StudentDataTermsLink() }
}
