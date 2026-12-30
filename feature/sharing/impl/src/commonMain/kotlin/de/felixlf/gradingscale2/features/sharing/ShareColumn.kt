package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * Title and content of a state. It scrolls by itself, as sheet bodies must. [titleModifier] keeps the title a heading; a
 * state whose title TalkBack has to read when it appears passes `screenReaderTitle()`, which is one.
 */
@Composable
internal fun ShareColumn(
    title: String,
    icon: ImageVector? = null,
    titleModifier: Modifier = Modifier.semantics { heading() },
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        icon?.let {
            Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
        }
        Text(text = title, style = MaterialTheme.typography.headlineSmall, modifier = titleModifier)
        content()
    }
}

@Preview(widthDp = 390)
@Composable
private fun ShareColumnPreview() = AppTheme(darkTheme = false) {
    Surface { ShareColumn(title = "Title") { Text("Content") } }
}
