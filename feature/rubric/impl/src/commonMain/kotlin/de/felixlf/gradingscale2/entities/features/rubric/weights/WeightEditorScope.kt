package de.felixlf.gradingscale2.entities.features.rubric.weights

import androidx.compose.runtime.Immutable

/**
 * Distinguishes top-level vs. nested sub-criterion editing scopes and carries [parentIndex]
 * so Stateless UI can resolve hierarchical rubric colours without embedding UI strings or
 * duplicating tree lookups.
 */
@Immutable
internal sealed interface WeightEditorScope {
    /** Editing the main criteria weights ("Weights of the main criteria"). */
    data object MainCriteria : WeightEditorScope

    /** Editing sub-criteria inside a parent criterion ("Weights inside <parentName>"). */
    @Immutable
    data class SubCriteria(
        val parentName: String,
        val parentIndex: Int,
    ) : WeightEditorScope
}
