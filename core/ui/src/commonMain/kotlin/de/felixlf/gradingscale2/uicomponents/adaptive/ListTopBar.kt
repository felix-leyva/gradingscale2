package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * The header of a list that is the first screen of its part: there is nothing above it, so it has no arrow. One for the
 * three lists of "Rubrics & Classes", so the title does not move when the part changes. The [action] wraps below the
 * title instead of being cut off.
 */
@Composable
fun ListTopBar(title: String, layout: AdaptiveLayout, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    val startPadding = if (layout == AdaptiveLayout.Desktop) 24.dp else 16.dp
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(start = startPadding, end = 16.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            TitleWithContext(title = title, context = null, layout = layout, modifier = Modifier.weight(1f))
            action()
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Preview(widthDp = 360)
@Composable
private fun ListTopBarPhonePreview() = AppTheme(darkTheme = false) { ListTopBar("Evaluations", AdaptiveLayout.Phone) }

@Preview(widthDp = 840)
@Composable
private fun ListTopBarDesktopDarkPreview() = AppTheme(darkTheme = true) {
    ListTopBar("Classes", AdaptiveLayout.Desktop) { Button(onClick = {}) { Text("New class") } }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ListTopBarHugeFontPreview() = AppTheme(darkTheme = false) { ListTopBar("Evaluations", AdaptiveLayout.Phone) }
