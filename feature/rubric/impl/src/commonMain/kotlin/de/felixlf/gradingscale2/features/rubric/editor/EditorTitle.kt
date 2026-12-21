package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_title
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Serif "Edit rubric" heading: 22/28 sp on phone, 24/32 sp on desktop; wraps instead of ellipsis (spec §11). */
@Composable
internal fun EditorTitle(fontSize: TextUnit, lineHeight: TextUnit, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.rubric_editor_title),
        style = MaterialTheme.typography.titleLarge.merge(
            TextStyle(fontFamily = FontFamily.Serif, fontSize = fontSize, lineHeight = lineHeight),
        ),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.semantics { heading() },
    )
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EditorTitleHugeFontPreview() = AppTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
        EditorTitle(fontSize = 22.sp, lineHeight = 28.sp)
    }
}
