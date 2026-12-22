package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface CriteriaDropTarget {
    val toMainIndex: Int
    val highlightRowKey: String

    /** The same target after its main criterion moved to [toMainIndex]. */
    fun withMainIndex(toMainIndex: Int): CriteriaDropTarget

    @Immutable
    data class MoveMain(
        override val toMainIndex: Int,
        override val highlightRowKey: String,
    ) : CriteriaDropTarget {
        override fun withMainIndex(toMainIndex: Int): CriteriaDropTarget = copy(toMainIndex = toMainIndex)
    }

    @Immutable
    data class MoveSub(
        override val toMainIndex: Int,
        val toSubIndex: Int,
        override val highlightRowKey: String,
    ) : CriteriaDropTarget {
        override fun withMainIndex(toMainIndex: Int): CriteriaDropTarget = copy(toMainIndex = toMainIndex)
    }
}
