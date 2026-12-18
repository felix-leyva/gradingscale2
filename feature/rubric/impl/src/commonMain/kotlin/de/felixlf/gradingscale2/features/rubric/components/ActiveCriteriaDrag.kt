package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface ActiveCriteriaDrag {
    val criterionId: String

    @Immutable
    data class Main(
        val mainIndex: Int,
        override val criterionId: String,
    ) : ActiveCriteriaDrag

    @Immutable
    data class Sub(
        val mainIndex: Int,
        val subIndex: Int,
        override val criterionId: String,
    ) : ActiveCriteriaDrag
}
