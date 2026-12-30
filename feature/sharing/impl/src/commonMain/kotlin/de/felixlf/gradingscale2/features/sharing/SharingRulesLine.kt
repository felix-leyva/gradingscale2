package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.share_rules_line
import de.felixlf.gradingscale2.core.ui.resources.share_rules_line_link
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Above "Share with everyone": what the button accepts, with the way to read it. */
@Composable
internal fun SharingRulesLine(onReadRules: () -> Unit, modifier: Modifier = Modifier) {
    val link = stringResource(Res.string.share_rules_line_link)
    val line = stringResource(Res.string.share_rules_line, link)
    val linkStyle = SpanStyle(
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        textDecoration = TextDecoration.Underline,
    )
    val text = buildAnnotatedString {
        append(line)
        val start = line.indexOf(link)
        addLink(
            clickable = LinkAnnotation.Clickable("sharing-rules", TextLinkStyles(linkStyle)) { onReadRules() },
            start = start,
            end = start + link.length,
        )
    }
    Text(
        text = text,
        modifier = modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Preview(widthDp = 390)
@Composable
private fun SharingRulesLinePreview() = AppTheme(darkTheme = false) {
    Surface { SharingRulesLine(onReadRules = {}) }
}
