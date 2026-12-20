package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.ui.Modifier

/** Per-item decoration of [descriptorListItems], resolved from the item's index over all emitted rows. */
internal class DescriptorRowDecoration(
    private val lastIndex: Int,
    private val rowModifier: (isFirst: Boolean, isLast: Boolean) -> Modifier,
    private val dividerAfterLastRow: Boolean,
) {
    fun modifierAt(index: Int): Modifier = rowModifier(index == 0, index == lastIndex)

    fun hasDividerAt(index: Int): Boolean = dividerAfterLastRow || index != lastIndex
}
