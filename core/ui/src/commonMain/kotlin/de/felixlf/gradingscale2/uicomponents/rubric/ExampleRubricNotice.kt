package de.felixlf.gradingscale2.uicomponents.rubric

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.example_rubric_notice
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Part of the app and not of the example's data, so no upload can leave it out. */
@Composable
fun ExampleRubricNotice(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.Info, contentDescription = null)
            Text(text = stringResource(Res.string.example_rubric_notice), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun ExampleRubricNoticeLightPreview() = AppTheme(darkTheme = false) { Surface { ExampleRubricNotice() } }

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ExampleRubricNoticeHugeDarkPreview() = AppTheme(darkTheme = true) { Surface { ExampleRubricNotice() } }
