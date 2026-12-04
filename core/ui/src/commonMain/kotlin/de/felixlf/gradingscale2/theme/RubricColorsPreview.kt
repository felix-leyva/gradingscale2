package de.felixlf.gradingscale2.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_preview_title_dark
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_preview_title_light
import de.felixlf.gradingscale2.theme.components.RubricCriterionPaletteSection
import de.felixlf.gradingscale2.theme.components.RubricLevelRampSection
import de.felixlf.gradingscale2.theme.components.RubricSubCriterionTintsSection
import de.felixlf.gradingscale2.theme.components.RubricSurfaceRolesSection
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import org.jetbrains.compose.resources.stringResource

@Composable
private fun RubricColorsShowcase(
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors
    val titleRes = if (rubricColors.isDark) {
        Res.string.rubric_colors_preview_title_dark
    } else {
        Res.string.rubric_colors_preview_title_light
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = colorScheme.background,
        contentColor = colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineSmall,
            )

            RubricSurfaceRolesSection()
            RubricCriterionPaletteSection()
            RubricSubCriterionTintsSection()
            RubricLevelRampSection()
        }
    }
}

@FormFactorPreviews
@Preview
@Composable
private fun RubricColorsLightPreview() = AppTheme(darkTheme = false) {
    RubricColorsShowcase()
}

@FormFactorPreviews
@Preview
@Composable
private fun RubricColorsDarkPreview() = AppTheme(darkTheme = true) {
    RubricColorsShowcase()
}
