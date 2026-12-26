package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Has no sub-criteria of its own: rubrics stop at two levels, and a recursive type could overflow on a bad row. */
@Serializable
internal data class SubCriterionBody(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("weight") val weight: Double,
)
