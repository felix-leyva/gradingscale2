package de.felixlf.gradingscale2.features.list.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_empty_desc
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_empty_title
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_menu_add_new_grade_scale
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.EmptyStateContent
import org.jetbrains.compose.resources.stringResource

/** The way out of a list without scales: the actions menu, which also adds one, needs a selected scale. */
@Composable
internal fun NoGradeScalesContent(
    onAddGradeScale: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EmptyStateContent(
        icon = Icons.AutoMirrored.Filled.ViewList,
        title = stringResource(Res.string.gradescale_list_empty_title),
        description = stringResource(Res.string.gradescale_list_empty_desc),
        modifier = modifier,
        action = {
            Button(onClick = onAddGradeScale) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(Res.string.gradescale_list_menu_add_new_grade_scale), textAlign = TextAlign.Center)
            }
        },
    )
}

@Composable
private fun NoGradeScalesContentPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) { NoGradeScalesContent(onAddGradeScale = {}) }
}

@Preview(widthDp = 360, heightDp = 480)
@Composable
private fun NoGradeScalesContentLightPreview() = NoGradeScalesContentPreview(darkTheme = false)

@Preview(widthDp = 360, heightDp = 480)
@Composable
private fun NoGradeScalesContentDarkPreview() = NoGradeScalesContentPreview(darkTheme = true)
