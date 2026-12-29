package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_delete
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_keep
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_open_rubric
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Below the grades: to the rubric, not now, or gone for good, which is asked again. */
@Composable
internal fun SetAsideActions(
    gradeCount: Int,
    modifier: Modifier = Modifier,
    onOpenRubric: () -> Unit = {},
    onKeep: () -> Unit = {},
    onDelete: () -> Unit = {},
) {
    val buttonModifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onOpenRubric, modifier = buttonModifier) {
            Text(stringResource(Res.string.sync_set_aside_open_rubric), textAlign = TextAlign.Center)
        }
        OutlinedButton(onClick = onKeep, modifier = buttonModifier) {
            Text(stringResource(Res.string.sync_set_aside_keep), textAlign = TextAlign.Center)
        }
        TextButton(
            onClick = onDelete,
            modifier = buttonModifier,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Text(pluralStringResource(Res.plurals.sync_set_aside_delete, gradeCount, gradeCount), textAlign = TextAlign.Center)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun SetAsideActionsPreview() = AppTheme(darkTheme = false) {
    Surface { SetAsideActions(gradeCount = 2) }
}
