package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface WeightEditRequest {
    val focusedIndex: Int

    @Immutable
    data class MainCriteria(
        val criterionId: String,
        override val focusedIndex: Int,
    ) : WeightEditRequest

    @Immutable
    data class SubCriteria(
        val parentCriterionId: String,
        val parentIndex: Int,
        override val focusedIndex: Int,
    ) : WeightEditRequest
}
