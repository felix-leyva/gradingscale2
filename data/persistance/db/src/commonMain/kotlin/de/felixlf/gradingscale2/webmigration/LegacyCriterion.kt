package de.felixlf.gradingscale2.webmigration

import kotlinx.serialization.Serializable

/** [de.felixlf.gradingscale2.entities.models.rubric.Criterion] as stored, without its `require`s. */
@Serializable
internal data class LegacyCriterion(
    val id: String,
    val name: String,
    val weight: Double,
    val subCriteria: List<LegacyCriterion> = emptyList(),
)
