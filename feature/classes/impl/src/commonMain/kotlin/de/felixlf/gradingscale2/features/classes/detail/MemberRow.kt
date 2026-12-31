package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_also_in
import de.felixlf.gradingscale2.core.ui.resources.classes_open_student
import de.felixlf.gradingscale2.core.ui.resources.classes_remove_member_cd
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassMemberItem
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.InitialsAvatar
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.isLargeFontScale
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/**
 * A member on the phone (board 52): avatar, name (wraps), "Also in Spanish club", × 48 dp. No confirmation (§5.4).
 * [onOpen] opens the student; × only removes from the class.
 */
@Composable
internal fun MemberRow(
    item: ClassMemberItem,
    className: String,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = nameOrMissing(item.name)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.classes_open_student), onClick = onOpen)
            .heightIn(min = 56.dp)
            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Above 150 % the decorative initials would leave a long surname less than one word per line; the name wins.
        if (!isLargeFontScale()) InitialsAvatar(initials = item.initials)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = if (item.isNameMissing) FontStyle.Italic else FontStyle.Normal),
                color = if (item.isNameMissing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            item.alsoInText?.let {
                Text(
                    text = stringResource(Res.string.classes_also_in, it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        RemoveMemberButton(
            contentDescription = stringResource(Res.string.classes_remove_member_cd, name, nameOrMissing(className)),
            onRemove = onRemove,
        )
    }
}

/** × with the "Remove Anna Becker from 9b" description; 48 dp on the phone, 40 dp in the desktop table. */
@Composable
internal fun RemoveMemberButton(
    contentDescription: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false,
) {
    IconButton(onClick = onRemove, modifier = modifier.size(if (isCompact) 40.dp else 48.dp)) {
        Icon(
            Icons.Rounded.Close,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun MemberRowPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Column {
            ClassesPreviewData.classNineB.members.take(2).forEach { MemberRow(item = it, className = "9b", onOpen = {}, onRemove = {}) }
            MemberRow(item = ClassMemberItem("x", "", "?", null), className = "9b", onOpen = {}, onRemove = {})
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun MemberRowLightPreview() = MemberRowPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun MemberRowDarkPreview() = MemberRowPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun MemberRowHugeFontPreview() = MemberRowPreview(darkTheme = false)
