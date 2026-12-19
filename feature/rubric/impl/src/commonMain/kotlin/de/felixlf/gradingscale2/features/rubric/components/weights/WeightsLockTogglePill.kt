package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_lock_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_unlock_cd
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

private val LOCK_ICON_SIZE = 20.dp

/**
 * Circular lock toggle pill using `rubricColors.warningContainer` / `onWarningContainer` when locked
 * and transparent / `onSurfaceVariant` when unlocked.
 */
@Composable
internal fun WeightsLockTogglePill(
    index: Int,
    displayName: String,
    isLocked: Boolean,
    enabled: Boolean,
    buttonSize: Dp,
    modifier: Modifier = Modifier,
    onCommand: (WeightsEditorCommand) -> Unit = {},
) {
    val rubricColors = MaterialTheme.rubricColors
    val background = if (isLocked) rubricColors.warningContainer else Color.Transparent
    val iconTint = if (isLocked) rubricColors.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant
    val label = stringResource(
        if (isLocked) Res.string.rubric_weights_unlock_cd else Res.string.rubric_weights_lock_cd,
        displayName,
    )
    Box(
        modifier = modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(background)
            .clickable(enabled = enabled, role = Role.Button) {
                onCommand(WeightsEditorCommand.ToggleLock(index))
            }
            .semantics {
                contentDescription = label
                toggleableState = if (isLocked) ToggleableState.On else ToggleableState.Off
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(LOCK_ICON_SIZE),
        )
    }
}

@Preview(name = "Lock Pill Unlocked Light")
@Composable
private fun WeightsLockTogglePillUnlockedLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsLockTogglePill(index = 0, displayName = "Grammar", isLocked = false, enabled = true, buttonSize = 44.dp)
    }
}

@Preview(name = "Lock Pill Locked Dark")
@Composable
private fun WeightsLockTogglePillLockedDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsLockTogglePill(index = 0, displayName = "Grammar", isLocked = true, enabled = true, buttonSize = 40.dp)
    }
}
