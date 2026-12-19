package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

/**
 * Immutable snapshot rendered by `WeightsEditorContent`.
 * - [canSplitEvenly] is `true` iff `items.size >= 2` and at least 2 items are unlocked.
 * - [canApply] remains `true` even while an invalid field draft is displayed: Apply flushes valid
 *   pending drafts and discards invalid ones, preserving the last valid split. It is `false` only
 *   if `items` is empty or `WeightMath.sumsToTotal` fails.
 */
@Immutable
internal data class WeightsEditorUIState(
    val scope: WeightsEditorScope,
    val items: ImmutableList<WeightsEditorItemState>,
    val handles: ImmutableList<WeightsDonutHandle>,
    val focusedIndex: Int,
    val inUseWarning: String?,
    val isOnlyOneUnlocked: Boolean,
    val canSplitEvenly: Boolean,
    val canApply: Boolean,
)
