package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_title
import org.jetbrains.compose.resources.stringResource

/** Serif "Edit rubric" heading: 22/28 sp on phone, 24/32 sp on desktop. */
@Composable
internal fun EditorTitle(fontSize: TextUnit, lineHeight: TextUnit, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.rubric_editor_title),
        style = MaterialTheme.typography.titleLarge.merge(
            TextStyle(fontFamily = FontFamily.Serif, fontSize = fontSize, lineHeight = lineHeight),
        ),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics { heading() },
    )
}
