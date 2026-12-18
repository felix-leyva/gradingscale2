package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion

@Immutable
internal data class CriterionDeleteTarget(
    val criterion: Criterion,
    val parentCriterionId: String? = null,
    val isMain: Boolean = parentCriterionId == null,
    val subCriteriaCount: Int = criterion.subCriteria.size,
)
