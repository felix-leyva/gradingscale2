package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_no_members
import de.felixlf.gradingscale2.core.ui.resources.classes_open_student
import de.felixlf.gradingscale2.core.ui.resources.classes_remove_member_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_table_also_in
import de.felixlf.gradingscale2.core.ui.resources.classes_table_name
import de.felixlf.gradingscale2.core.ui.resources.classes_table_none
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassMemberItem
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.InitialsAvatar
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop members table (board 61): "NAME · 6" / "ALSO IN" header, raised rows (32 dp avatar, "–" without another class, × 40 dp; a tap
 * beside × opens the student) and the quick add as its footer. Plain Column: it sits in a FlowRow item beside the Evaluations card, where a
 * lazy list cannot be measured, and a class roster is bounded (≈ 30).
 */
@Composable
internal fun MembersTable(
    uiState: ClassUIState,
    onCommand: (ClassCommand) -> Unit,
    onOpenStudent: (studentId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
    ) {
        TableHeader(memberCount = uiState.studentCount)
        Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.rubricColors.raisedCard)) {
            uiState.members.forEachIndexed { index, member ->
                if (index > 0) HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                MemberTableRow(
                    member = member,
                    className = uiState.name,
                    onOpen = { onOpenStudent(member.studentId) },
                    onRemove = { onCommand(ClassCommand.RemoveMember(member.studentId)) },
                )
            }
            if (uiState.members.isEmpty()) {
                Text(
                    text = stringResource(Res.string.classes_no_members),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        QuickAddSection(uiState = uiState, onCommand = onCommand, isDesktop = true, modifier = Modifier.padding(12.dp))
    }
}

@Composable
private fun TableHeader(memberCount: Int) {
    val style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(start = 16.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.classes_table_name, memberCount),
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1.2f),
        )
        Text(
            text = stringResource(Res.string.classes_table_also_in),
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(40.dp))
    }
}

@Composable
private fun MemberTableRow(member: ClassMemberItem, className: String, onOpen: () -> Unit, onRemove: () -> Unit) {
    val name = nameOrMissing(member.name)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.classes_open_student), onClick = onOpen)
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1.2f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InitialsAvatar(initials = member.initials, size = 32.dp)
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontStyle = if (member.isNameMissing) FontStyle.Italic else FontStyle.Normal,
                ),
                color = if (member.isNameMissing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = member.alsoInText ?: stringResource(Res.string.classes_table_none),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        RemoveMemberButton(
            contentDescription = stringResource(Res.string.classes_remove_member_cd, name, nameOrMissing(className)),
            onRemove = onRemove,
            isCompact = true,
        )
    }
}

@Composable
private fun MembersTablePreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        MembersTable(uiState = uiState, onCommand = {}, onOpenStudent = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 800)
@Composable
private fun MembersTableLightPreview() = MembersTablePreview(darkTheme = false, uiState = ClassesPreviewData.classNineB)

@Preview(widthDp = 480)
@Composable
private fun MembersTableQuickAddDarkPreview() = MembersTablePreview(darkTheme = true, uiState = ClassesPreviewData.quickAddSo)

@Preview(widthDp = 480)
@Composable
private fun MembersTableEmptyPreview() = MembersTablePreview(darkTheme = false, uiState = ClassesPreviewData.noMembers)
