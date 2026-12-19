package de.felixlf.gradingscale2.features.rubric.components.share

import de.felixlf.gradingscale2.entities.rubric.CriterionShare

/** Semantic legend note without strings, so the rule is unit-testable; mapped to resources in the UI. */
internal sealed interface GradeShareNote {
    data class SubCriteriaCount(val count: Int) : GradeShareNote

    data object GradedDirectly : GradeShareNote

    data class OfParent(val localWeight: Double, val parentName: String) : GradeShareNote

    companion object {
        fun from(share: CriterionShare): GradeShareNote = when (share) {
            is CriterionShare.Main -> if (share.isGradedDirectly) GradedDirectly else SubCriteriaCount(share.subCount)
            is CriterionShare.Sub -> OfParent(localWeight = share.localWeight, parentName = share.parentName)
        }
    }
}
