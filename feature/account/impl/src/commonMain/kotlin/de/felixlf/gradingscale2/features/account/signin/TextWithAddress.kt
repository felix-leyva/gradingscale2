package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.theme.AppTheme

/** A sentence about an address, with the address in bold so that a typing mistake stands out. */
@Composable
internal fun TextWithAddress(sentence: String, address: String) {
    Text(text = bolded(sentence, address), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun bolded(sentence: String, part: String): AnnotatedString = buildAnnotatedString {
    append(sentence)
    val start = sentence.indexOf(part)
    if (part.isNotEmpty() && start >= 0) addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, start + part.length)
}

@Preview(widthDp = 390)
@Composable
private fun TextWithAddressPreview() = AppTheme(darkTheme = false) {
    Surface { TextWithAddress("We sent a link to felix@example.com.", "felix@example.com") }
}
