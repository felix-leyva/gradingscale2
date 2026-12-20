package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_edit
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_back_to_criteria
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/**
 * Phone mode switch under the card: "Edit descriptors" (warningContainer pill, pencil; tertiary renders blue, #18
 * deviation 7) or "Back to criteria and weights" (outlined, arrow, primary text). Full width, 48 dp.
 */
@Composable
internal fun DescriptorModeToggle(isDescriptorMode: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val buttonModifier = modifier.fillMaxWidth().heightIn(min = 48.dp)
    if (isDescriptorMode) {
        OutlinedButton(
            onClick = onToggle,
            modifier = buttonModifier,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        ) {
            ToggleLabel(icon = Icons.AutoMirrored.Rounded.ArrowBack, text = stringResource(Res.string.rubric_editor_back_to_criteria))
        }
    } else {
        Button(
            onClick = onToggle,
            modifier = buttonModifier,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.rubricColors.warningContainer,
                contentColor = MaterialTheme.rubricColors.onWarningContainer,
            ),
        ) {
            ToggleLabel(icon = Icons.Outlined.Edit, text = stringResource(Res.string.rubric_descriptors_edit))
        }
    }
}

@Composable
private fun ToggleLabel(icon: ImageVector, text: String) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(modifier = Modifier.width(8.dp))
    Text(text = text, textAlign = TextAlign.Center)
}

@Composable
private fun DescriptorModeTogglePreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DescriptorModeToggle(isDescriptorMode = false, onToggle = {})
            DescriptorModeToggle(isDescriptorMode = true, onToggle = {})
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun DescriptorModeToggleLightPreview() = DescriptorModeTogglePreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun DescriptorModeToggleDarkPreview() = DescriptorModeTogglePreview(darkTheme = true)
