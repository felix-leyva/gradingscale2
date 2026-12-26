package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class CriterionBody(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("weight") val weight: Double,
    @SerialName("subCriteria") val subCriteria: List<SubCriterionBody>,
)
