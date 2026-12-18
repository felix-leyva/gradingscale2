package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface CriteriaDropTarget {
    val highlightRowKey: String

    @Immutable
    data class MoveMain(
        val toMainIndex: Int,
        override val highlightRowKey: String,
    ) : CriteriaDropTarget

    @Immutable
    data class MoveSub(
        val toMainIndex: Int,
        val toSubIndex: Int,
        override val highlightRowKey: String,
    ) : CriteriaDropTarget
}
