package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_all_students
import de.felixlf.gradingscale2.core.ui.resources.classes_back_cd
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIState
import de.felixlf.gradingscale2.features.classes.components.SerifTitle
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** ← · serif "All students" over "14 students in 3 classes" (board 58). */
@Composable
internal fun AllStudentsPhoneHeader(uiState: AllStudentsUIState, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.classes_back_cd))
            }
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                SerifTitle(text = stringResource(Res.string.classes_all_students))
                if (!uiState.isLoading) {
                    Text(
                        text = allStudentsMetaText(uiState.totalCount, uiState.activeClassCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun AllStudentsPhoneHeaderPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        AllStudentsPhoneHeader(uiState = StudentsPreviewData.allStudents, onBack = {})
    }
}

@Preview(widthDp = 360)
@Composable
private fun AllStudentsPhoneHeaderLightPreview() = AllStudentsPhoneHeaderPreview(darkTheme = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun AllStudentsPhoneHeaderHugeFontDarkPreview() = AllStudentsPhoneHeaderPreview(darkTheme = true)
