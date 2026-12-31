package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_rubric
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_more_cd
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ALPHA = 0.6f

/** "⋮" at the end of the editor's title, on phone and desktop. The menu closes before the choice is told. */
@Composable
internal fun EditorMoreMenu(onDeleteRubric: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    var isExpanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(
            onClick = { isExpanded = true },
            enabled = enabled,
            colors = IconButtonDefaults.iconButtonColors(disabledContentColor = LocalContentColor.current.copy(alpha = DISABLED_ALPHA)),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(Res.string.rubric_editor_more_cd))
        }
        DropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
            EditorMoreMenuItems(
                onDeleteRubric = {
                    isExpanded = false
                    onDeleteRubric()
                },
            )
        }
    }
}

/** The row alone: a menu is a window of its own, which does not render in a preview. */
@Composable
internal fun EditorMoreMenuItems(onDeleteRubric: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text = stringResource(Res.string.rubric_editor_delete_rubric), style = MaterialTheme.typography.bodyLarge) },
        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
        onClick = onDeleteRubric,
    )
}

@Composable
private fun EditorMoreMenuPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            EditorMoreMenu(onDeleteRubric = {}, enabled = true)
            EditorMoreMenu(onDeleteRubric = {}, enabled = false)
            EditorMoreMenuItems(onDeleteRubric = {})
        }
    }
}

@Preview(widthDp = 220)
@Composable
private fun EditorMoreMenuLightPreview() = EditorMoreMenuPreview(darkTheme = false)

@Preview(widthDp = 260, fontScale = 2f)
@Composable
private fun EditorMoreMenuHugeFontDarkPreview() = EditorMoreMenuPreview(darkTheme = true)
