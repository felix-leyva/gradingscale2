package de.felixlf.gradingscale2.export.ownbutton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.data_export_title
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.cappedFontScaleFactor
import org.jetbrains.compose.resources.stringResource

/** At the bottom of a navigation rail; narrow rails show no [showLabel]. */
@Composable
internal fun ExportRailItem(showLabel: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val name = stringResource(Res.string.data_export_title)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Outlined.TableChart, contentDescription = name)
        if (showLabel) RailLabel(name)
    }
}

/** The rail does not grow with the text, so the text stops before a word breaks in the middle. The icon has the name already. */
@Composable
private fun RailLabel(text: String) {
    val factor = cappedFontScaleFactor(MAX_LABEL_FONT_SCALE)
    val style = MaterialTheme.typography.labelMedium
    Text(
        text = text,
        style = style,
        fontSize = style.fontSize * factor,
        lineHeight = style.lineHeight * factor,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics {},
    )
}

private const val MAX_LABEL_FONT_SCALE = 1.3f

@Preview
@Composable
private fun ExportRailItemLabelPreview() = AppTheme(darkTheme = false) {
    Surface(modifier = Modifier.width(80.dp)) { ExportRailItem(showLabel = true, onClick = {}) }
}

@Preview
@Composable
private fun ExportRailItemNarrowDarkPreview() = AppTheme(darkTheme = true) {
    Surface(modifier = Modifier.width(60.dp)) { ExportRailItem(showLabel = false, onClick = {}) }
}
