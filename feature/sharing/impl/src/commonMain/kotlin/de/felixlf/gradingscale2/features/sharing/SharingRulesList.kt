package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rules_contact
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.AppContact
import org.jetbrains.compose.resources.stringResource

private val MIN_EMAIL_SIZE = 8.sp

/** The points of the sharing rules, each with its sign, and where to write to. */
@Composable
internal fun SharingRulesList(modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SharingRule.entries.forEach { rule ->
            SharingRuleRow(rule.icon) {
                Text(text = stringResource(rule.text), style = MaterialTheme.typography.bodyMedium)
            }
        }
        SharingRuleRow(Icons.Outlined.Email) { ContactAddress() }
    }
}

@Composable
private fun SharingRuleRow(icon: ImageVector, content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.padding(top = 2.dp).size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        content()
    }
}

/** Selectable, to copy it. The address goes on its own line where it has to, and shrinks rather than break in a word. */
@Composable
private fun ContactAddress() {
    val style = MaterialTheme.typography.bodyMedium
    SelectionContainer {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = stringResource(Res.string.rules_contact), style = style)
            Text(
                text = AppContact.EMAIL,
                style = style,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = MIN_EMAIL_SIZE, maxFontSize = style.fontSize),
            )
        }
    }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SharingRulesListPreview() = AppTheme(darkTheme = false) {
    Surface { SharingRulesList(Modifier.padding(24.dp)) }
}
