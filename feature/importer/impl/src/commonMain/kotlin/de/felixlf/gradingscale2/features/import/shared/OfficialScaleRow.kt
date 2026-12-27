package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_section_official
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** A scale of the public catalogue; a tap opens today's import dialog. */
@Composable
internal fun OfficialScaleRow(name: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        // The badge goes below the name where both do not fit on a line.
        FlowRow(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = name, style = MaterialTheme.typography.bodyLarge)
            SharedChip(stringResource(Res.string.shared_section_official), icon = Icons.Rounded.Check)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun OfficialScaleRowPreview() = AppTheme(darkTheme = false) { OfficialScaleRow("German grades 1–6", onClick = {}) }

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun OfficialScaleRowLargeTextPreview() = AppTheme(darkTheme = true) {
    OfficialScaleRow("KMK-Standard Oberstufe und Abiturprüfungen", onClick = {})
}
