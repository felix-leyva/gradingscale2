package de.felixlf.gradingscale2.features.rubric.weights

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_close_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_subtitle_desktop
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_subtitle_phone
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_title_main
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_title_sub
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightEditorScope
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Contextual modal header displaying main vs. sub-criterion title, adaptive subtitle, and close action.
 */
@Composable
internal fun WeightsEditorHeader(
    scope: WeightEditorScope,
    layout: CriteriaTreeLayout,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDesktop = layout == CriteriaTreeLayout.Desktop
    val nameMissing = stringResource(Res.string.rubric_criteria_name_missing)
    val title = when (scope) {
        WeightEditorScope.MainCriteria -> stringResource(Res.string.rubric_weights_title_main)
        is WeightEditorScope.SubCriteria -> {
            val resolvedName = scope.parentName.trim().ifEmpty { nameMissing }
            stringResource(Res.string.rubric_weights_title_sub, resolvedName)
        }
    }
    val subtitle = stringResource(
        if (isDesktop) Res.string.rubric_weights_subtitle_desktop else Res.string.rubric_weights_subtitle_phone,
    )
    val titleStyle = if (isDesktop) {
        MaterialTheme.typography.headlineSmall.copy(
            fontFamily = FontFamily.Serif,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Normal,
        )
    } else {
        MaterialTheme.typography.titleLarge.copy(
            fontFamily = FontFamily.Default,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Normal,
        )
    }
    val subtitleStyle = if (isDesktop) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(if (isDesktop) 12.dp else 8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(if (isDesktop) 4.dp else 2.dp),
        ) {
            Text(
                text = title,
                style = titleStyle,
                color = colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = subtitleStyle,
                color = colorScheme.onSurfaceVariant,
            )
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier.size(if (isDesktop) 48.dp else 44.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(Res.string.rubric_weights_close_cd),
                tint = colorScheme.onSurface,
            )
        }
    }
}

@Preview
@Composable
private fun WeightsEditorHeaderPhoneLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsEditorHeader(
            scope = WeightEditorScope.MainCriteria,
            layout = CriteriaTreeLayout.Phone,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview
@Composable
private fun WeightsEditorHeaderDesktopSubDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsEditorHeader(
            scope = WeightEditorScope.SubCriteria(parentName = "Grammar", parentIndex = 1),
            layout = CriteriaTreeLayout.Desktop,
            modifier = Modifier.padding(24.dp),
        )
    }
}
