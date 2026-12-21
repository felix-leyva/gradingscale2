package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_add_now
import de.felixlf.gradingscale2.core.ui.resources.classes_add_students
import de.felixlf.gradingscale2.core.ui.resources.classes_add_students_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_add_to_meta
import de.felixlf.gradingscale2.core.ui.resources.classes_close_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_student_count
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsState
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Phone: "Add students" over "to 9b · 6 students now" (22/28); desktop: "Add students to 9b" over "6 students now"
 * (24/32). Close 48 dp on both. A blank class name reads "Name missing" (#46).
 */
@Composable
internal fun AddStudentsHeader(state: AddStudentsState, isDesktop: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val className = nameOrMissing(state.className)
    val members = pluralStringResource(Res.plurals.classes_student_count, state.memberCount, state.memberCount)
    val title = if (isDesktop) {
        stringResource(
            Res.string.classes_add_students_cd,
            className,
        )
    } else {
        stringResource(Res.string.classes_add_students)
    }
    val meta = if (isDesktop) {
        stringResource(
            Res.string.classes_add_now,
            members,
        )
    } else {
        stringResource(Res.string.classes_add_to_meta, className, members)
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(
            start = 24.dp,
            end = if (isDesktop) 16.dp else 12.dp,
            top = if (isDesktop) 20.dp else 0.dp,
            bottom = 8.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = if (isDesktop) 24.sp else 22.sp,
                    lineHeight = if (isDesktop) 32.sp else 28.sp,
                    fontWeight = FontWeight.Normal,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(text = meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.classes_close_cd))
        }
    }
}

@Composable
private fun AddStudentsHeaderPreview(darkTheme: Boolean, isDesktop: Boolean, state: AddStudentsState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = if (isDesktop) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow) {
        AddStudentsHeader(state = state, isDesktop = isDesktop, onClose = {})
    }
}

@Preview(widthDp = 360)
@Composable
private fun AddStudentsHeaderPhonePreview() = AddStudentsHeaderPreview(
    darkTheme = false,
    isDesktop = false,
    state = AddStudentsPreviewData.board54,
)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun AddStudentsHeaderPhoneHugeDarkPreview() = AddStudentsHeaderPreview(
    darkTheme = true,
    isDesktop = false,
    state = AddStudentsPreviewData.board54.copy(className = ""),
)

@Preview(widthDp = 860)
@Composable
private fun AddStudentsHeaderDesktopPreview() = AddStudentsHeaderPreview(
    darkTheme = false,
    isDesktop = true,
    state = AddStudentsPreviewData.board54,
)
