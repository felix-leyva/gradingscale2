package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.runtime.Immutable

/**
 * Transient inline explanation shown after an invalid draft reverts to [previousPercent].
 * Cleared on the next edit or valid mutation.
 */
@Immutable
internal data class WeightsEditorRevertNotice(
    val previousPercent: Int,
    val reason: WeightsEditorFieldError,
)
