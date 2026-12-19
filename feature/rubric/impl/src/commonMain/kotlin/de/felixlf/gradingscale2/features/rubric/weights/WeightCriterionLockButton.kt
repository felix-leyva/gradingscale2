package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_lock_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_locked_state
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_unlock_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_unlocked_state
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/**
 * Circular lock toggle matching the warning-container locked pill from the rubric weights design
 * while exposing explicit action and state semantics for screen readers.
 */
@Composable
internal fun WeightCriterionLockButton(
    displayName: String,
    isLocked: Boolean,
    canToggleLock: Boolean,
    buttonSize: Dp,
    onToggleLock: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors
    val lockActionDescription = stringResource(
        if (isLocked) Res.string.rubric_weights_unlock_cd else Res.string.rubric_weights_lock_cd,
        displayName,
    )
    val lockStateDescription = stringResource(
        if (isLocked) Res.string.rubric_weights_locked_state else Res.string.rubric_weights_unlocked_state,
    )
    val containerColor = if (isLocked) rubricColors.warningContainer else Color.Transparent
    val iconTint = when {
        isLocked -> rubricColors.onWarningContainer
        canToggleLock -> colorScheme.onSurfaceVariant
        else -> colorScheme.onSurface.copy(alpha = 0.38f)
    }

    IconButton(
        onClick = onToggleLock,
        enabled = canToggleLock,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = containerColor,
            contentColor = iconTint,
            disabledContainerColor = containerColor,
            disabledContentColor = colorScheme.onSurface.copy(alpha = 0.38f),
        ),
        modifier = modifier
            .size(buttonSize)
            .semantics {
                contentDescription = lockActionDescription
                stateDescription = lockStateDescription
            },
    ) {
        Icon(
            imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun WeightCriterionLockButtonPreviewRow(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WeightCriterionLockButton(
                displayName = "Grammar",
                isLocked = false,
                canToggleLock = true,
                buttonSize = 44.dp,
            )
            WeightCriterionLockButton(
                displayName = "Accents",
                isLocked = true,
                canToggleLock = true,
                buttonSize = 40.dp,
            )
            WeightCriterionLockButton(
                displayName = "Conjugation",
                isLocked = false,
                canToggleLock = false,
                buttonSize = 44.dp,
            )
        }
    }
}

@Preview
@Composable
private fun WeightCriterionLockButtonLightPreview() {
    WeightCriterionLockButtonPreviewRow(darkTheme = false)
}

@Preview
@Composable
private fun WeightCriterionLockButtonDarkPreview() {
    WeightCriterionLockButtonPreviewRow(darkTheme = true)
}
