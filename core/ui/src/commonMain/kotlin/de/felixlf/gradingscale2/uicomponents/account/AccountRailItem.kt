package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.cappedFontScaleFactor
import de.felixlf.gradingscale2.uicomponents.fittedLabelStyle

/** The account button at the bottom of a navigation rail; narrow rails show no [showLabel]. */
@Composable
fun AccountRailItem(
    indicator: AccountIndicator,
    initial: String?,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = accountDescription(indicator)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AccountAvatar(indicator, initial)
        if (showLabel) RailLabel(accountLabel(indicator))
    }
}

/**
 * One word in an 80 dp rail: with larger text it grows only as far as the word stays whole, and it is never smaller than
 * at the normal text size. Where the word would break even then, the avatar stands alone. Screen readers get the
 * description.
 */
@Composable
private fun RailLabel(text: String) {
    val factor = cappedFontScaleFactor(MAX_LABEL_FONT_SCALE)
    val base = MaterialTheme.typography.labelMedium
    val largest = base.copy(
        fontSize = base.fontSize * factor,
        lineHeight = base.lineHeight * factor,
        letterSpacing = base.letterSpacing * factor,
        fontWeight = FontWeight.Bold,
    )
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val style = fittedLabelStyle(text, largest, maxWidth, unscaledSize = base.fontSize.value.dp) ?: return@BoxWithConstraints
        Text(
            text = text,
            style = style,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics {},
        )
    }
}

private const val MAX_LABEL_FONT_SCALE = 1.3f

@Preview
@Composable
private fun AccountRailItemLabelPreview() = AppTheme(darkTheme = false) {
    Surface(modifier = Modifier.width(80.dp)) {
        AccountRailItem(AccountIndicator.SignedOut, initial = null, showLabel = true, onClick = {})
    }
}

@Preview
@Composable
private fun AccountRailItemNarrowDarkPreview() = AppTheme(darkTheme = true) {
    Surface(modifier = Modifier.width(60.dp)) {
        AccountRailItem(AccountIndicator.Expired, initial = "F", showLabel = false, onClick = {})
    }
}
