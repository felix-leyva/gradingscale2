package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.moderation_block_hint
import de.felixlf.gradingscale2.core.ui.resources.moderation_block_person
import de.felixlf.gradingscale2.core.ui.resources.moderation_hide_rubric
import de.felixlf.gradingscale2.core.ui.resources.moderation_hide_scale
import de.felixlf.gradingscale2.core.ui.resources.moderation_no_name
import de.felixlf.gradingscale2.core.ui.resources.moderation_report_person
import de.felixlf.gradingscale2.core.ui.resources.report_title_rubric
import de.felixlf.gradingscale2.core.ui.resources.report_title_scale
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.feature.sharing.api.ModerationTarget
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** What can be done about a shared item and who shared it. The menu closes before the choice is told. */
@Composable
internal fun ModerationMenu(
    target: ModerationTarget,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onReportItem: () -> Unit,
    onHide: () -> Unit,
    onReportPerson: () -> Unit,
    onBlock: () -> Unit,
) {
    val closing: (() -> Unit) -> () -> Unit = { action ->
        {
            onDismiss()
            action()
        }
    }
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        ModerationMenuItems(target, closing(onReportItem), closing(onHide), closing(onReportPerson), closing(onBlock))
    }
}

/** The rows alone: a menu is a window of its own, which does not render in a preview. */
@Composable
internal fun ModerationMenuItems(
    target: ModerationTarget,
    onReportItem: () -> Unit = {},
    onHide: () -> Unit = {},
    onReportPerson: () -> Unit = {},
    onBlock: () -> Unit = {},
) {
    val isRubric = target.type == SharedType.Rubrics
    MenuRow(
        icon = Icons.Outlined.Flag,
        text = stringResource(if (isRubric) Res.string.report_title_rubric else Res.string.report_title_scale),
        onClick = onReportItem,
    )
    MenuRow(
        icon = Icons.Outlined.VisibilityOff,
        text = stringResource(if (isRubric) Res.string.moderation_hide_rubric else Res.string.moderation_hide_scale),
        onClick = onHide,
    )
    MenuRow(
        icon = Icons.Outlined.Person,
        text = stringResource(Res.string.moderation_report_person),
        hint = target.sharedBy ?: stringResource(Res.string.moderation_no_name),
        onClick = onReportPerson,
    )
    MenuRow(
        icon = Icons.Outlined.Block,
        text = stringResource(Res.string.moderation_block_person),
        hint = stringResource(Res.string.moderation_block_hint),
        onClick = onBlock,
    )
}

@Composable
private fun MenuRow(icon: ImageVector, text: String, onClick: () -> Unit, hint: String? = null) = DropdownMenuItem(
    text = {
        Column {
            Text(text = text, style = MaterialTheme.typography.bodyLarge)
            hint?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    },
    leadingIcon = { Icon(icon, contentDescription = null) },
    onClick = onClick,
)

@Preview(widthDp = 260)
@Composable
private fun ModerationMenuPreview() = AppTheme(darkTheme = false) {
    Surface { Column { ModerationMenuItems(ModerationPreviewData.rubric) } }
}

@Preview(widthDp = 260, fontScale = 2f)
@Composable
private fun ModerationMenuUnnamedPreview() = AppTheme(darkTheme = true) {
    Surface { Column { ModerationMenuItems(ModerationPreviewData.unnamedScale) } }
}
