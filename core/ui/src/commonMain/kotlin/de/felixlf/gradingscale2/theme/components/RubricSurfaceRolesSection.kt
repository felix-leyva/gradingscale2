package de.felixlf.gradingscale2.theme.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_role_error
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_role_inverse_surface
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_role_primary_container
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_role_raised_card
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_role_surface_container
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_role_surface_container_low
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_role_warning_container
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_role_warning_text
import de.felixlf.gradingscale2.core.ui.resources.rubric_colors_section_surface_roles
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/**
 * Preview section demonstrating the surface hierarchy (`surfaceContainerLow` → `surfaceContainer` → `raisedCard`)
 * and semantic rubric status roles (`primaryContainer`, `warningContainer`, `warning`, `error`, `inverseSurface`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RubricSurfaceRolesSection(
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(Res.string.rubric_colors_section_surface_roles),
            style = MaterialTheme.typography.titleMedium,
        )

        Surface(
            color = colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(Res.string.rubric_colors_role_surface_container_low),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )

                Surface(
                    color = colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.rubric_colors_role_surface_container),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )

                        Surface(
                            color = rubricColors.raisedCard,
                            contentColor = colorScheme.onSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(
                                    text = stringResource(Res.string.rubric_colors_role_raised_card),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = stringResource(Res.string.rubric_colors_role_warning_text),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = rubricColors.warning,
                                )
                            }
                        }
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RolePill(
                label = stringResource(Res.string.rubric_colors_role_primary_container),
                container = colorScheme.primaryContainer,
                content = colorScheme.onPrimaryContainer,
            )
            RolePill(
                label = stringResource(Res.string.rubric_colors_role_warning_container),
                container = rubricColors.warningContainer,
                content = rubricColors.onWarningContainer,
            )
            RolePill(
                label = stringResource(Res.string.rubric_colors_role_error),
                container = colorScheme.errorContainer,
                content = colorScheme.onErrorContainer,
            )
            RolePill(
                label = stringResource(Res.string.rubric_colors_role_inverse_surface),
                container = colorScheme.inverseSurface,
                content = colorScheme.inversePrimary,
            )
        }
    }
}

@Preview
@Composable
private fun RubricSurfaceRolesSectionLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.background) {
        RubricSurfaceRolesSection(modifier = Modifier.padding(16.dp))
    }
}

@Preview
@Composable
private fun RubricSurfaceRolesSectionDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.background) {
        RubricSurfaceRolesSection(modifier = Modifier.padding(16.dp))
    }
}
