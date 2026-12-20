package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf

/** Usage-dependent inputs grouped into one typed flow (at most 5 typed combine inputs, presentation-uimodel §3.3). */
internal data class UsageInputs(
    val usage: RubricUsage?,
    val deleteImpacts: ImmutableMap<String, CriterionGradeCount>,
) {
    companion object {
        /** Before usage is known the editor keeps loading, so nothing graded can change unconfirmed. */
        val Unknown: UsageInputs = UsageInputs(usage = null, deleteImpacts = persistentMapOf())
    }
}
