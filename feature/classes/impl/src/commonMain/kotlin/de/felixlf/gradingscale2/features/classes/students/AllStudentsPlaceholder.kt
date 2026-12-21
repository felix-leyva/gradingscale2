package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_all_students
import de.felixlf.gradingscale2.core.ui.resources.classes_back_cd
import de.felixlf.gradingscale2.features.classes.components.SerifTitle
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Part B stub of All students (#46 commit 2): the route and the desktop pane exist so navigation and the selection
 * are complete; the list, the student sheet / panel and Delete student (AC-11–13) replace it in commit 3.
 * [onBack] null = desktop pane (no Back).
 */
@Composable
internal fun AllStudentsPlaceholder(onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = if (onBack != null) 4.dp else 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.classes_back_cd))
                    }
                }
                SerifTitle(
                    text = stringResource(Res.string.classes_all_students),
                    modifier = Modifier.padding(start = 4.dp).semantics { heading() },
                )
            }
            if (onBack != null) HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Preview(widthDp = 360, heightDp = 200)
@Composable
private fun AllStudentsPlaceholderPhonePreview() = AppTheme(darkTheme = false) { AllStudentsPlaceholder(onBack = {}) }

@Preview(widthDp = 600, heightDp = 200)
@Composable
private fun AllStudentsPlaceholderPaneDarkPreview() = AppTheme(darkTheme = true) { AllStudentsPlaceholder(onBack = null) }
