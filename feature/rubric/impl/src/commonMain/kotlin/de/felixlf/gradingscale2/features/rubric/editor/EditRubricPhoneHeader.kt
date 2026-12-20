package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.entities.features.rubric.editor.SaveStatus
import de.felixlf.gradingscale2.theme.AppTheme

/** ← · "Edit rubric" (serif 22/28) · save status; min 64 dp, bottom 1 dp outlineVariant (screen 27). */
@Composable
internal fun EditRubricPhoneHeader(
    saveStatus: SaveStatus?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditorBackButton(onBack = onBack)
            EditorTitle(fontSize = 22.sp, lineHeight = 28.sp, modifier = Modifier.weight(1f).padding(start = 4.dp, end = 8.dp))
            saveStatus?.let { SaveStatusLabel(status = it, modifier = Modifier.padding(end = 12.dp)) }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun EditRubricPhoneHeaderPreview(darkTheme: Boolean, saveStatus: SaveStatus?) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        EditRubricPhoneHeader(saveStatus = saveStatus, onBack = {})
    }
}

@Preview(widthDp = 390)
@Composable
private fun EditRubricPhoneHeaderLightPreview() = EditRubricPhoneHeaderPreview(darkTheme = false, saveStatus = SaveStatus.Saved)

@Preview(widthDp = 390)
@Composable
private fun EditRubricPhoneHeaderFailedDarkPreview() = EditRubricPhoneHeaderPreview(darkTheme = true, saveStatus = SaveStatus.Failed)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EditRubricPhoneHeaderLargeFontPreview() = EditRubricPhoneHeaderPreview(darkTheme = false, saveStatus = SaveStatus.Pending)
