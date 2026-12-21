package de.felixlf.gradingscale2.features.classes.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_new_class
import de.felixlf.gradingscale2.core.ui.resources.classes_title
import de.felixlf.gradingscale2.features.classes.components.SerifTitle
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Desktop header (board 61): serif "Classes" 24/32 and the filled "+ New class" pill; wraps instead of clipping. */
@Composable
internal fun ClassesDesktopHeader(onNewClass: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            SerifTitle(
                text = stringResource(Res.string.classes_title),
                fontSize = 24.sp,
                lineHeight = 32.sp,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = onNewClass,
                modifier = Modifier.heightIn(min = 40.dp),
                contentPadding = PaddingValues(start = 14.dp, end = 20.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(text = stringResource(Res.string.classes_new_class), modifier = Modifier.padding(start = 8.dp))
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ClassesDesktopHeaderPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) { ClassesDesktopHeader(onNewClass = {}) }
}

@Preview(widthDp = 840)
@Composable
private fun ClassesDesktopHeaderLightPreview() = ClassesDesktopHeaderPreview(darkTheme = false)

@Preview(widthDp = 840)
@Composable
private fun ClassesDesktopHeaderDarkPreview() = ClassesDesktopHeaderPreview(darkTheme = true)
