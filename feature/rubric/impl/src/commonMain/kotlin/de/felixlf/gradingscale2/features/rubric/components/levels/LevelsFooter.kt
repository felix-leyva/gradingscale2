package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_add
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Card footer: "+ Add level" and the status ("4 levels · 4 descriptors per criterion" or the red reason Next is off). */
@Composable
internal fun LevelsFooter(
    status: CustomLevelsStatus,
    levelCount: Int,
    canAddLevel: Boolean,
    onAddLevel: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colorScheme.surfaceContainerLow)
            .padding(start = 4.dp, top = 6.dp, end = 16.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onAddLevel,
            enabled = canAddLevel,
            contentPadding = PaddingValues(start = 8.dp, top = 6.dp, end = 12.dp, bottom = 6.dp),
            modifier = Modifier.heightIn(min = 40.dp),
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                text = stringResource(Res.string.rubric_levels_add),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        Text(
            text = levelsStatusText(status, levelCount),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
            color = if (status == CustomLevelsStatus.Ready) colorScheme.primary else colorScheme.error,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LevelsFooterPreview(darkTheme: Boolean, status: CustomLevelsStatus, levelCount: Int) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        LevelsFooter(status = status, levelCount = levelCount, canAddLevel = true)
    }
}

@Preview(widthDp = 390)
@Composable
private fun LevelsFooterReadyLightPreview() = LevelsFooterPreview(darkTheme = false, status = CustomLevelsStatus.Ready, levelCount = 4)

@Preview(widthDp = 390)
@Composable
private fun LevelsFooterErrorsDarkPreview() = LevelsFooterPreview(darkTheme = true, status = CustomLevelsStatus.HasErrors, levelCount = 4)
