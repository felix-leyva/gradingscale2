package de.felixlf.gradingscale2.entities.models.remote

import kotlinx.serialization.Serializable

/**
 * Data class representing a grade scale.
 * @property gradeScaleName The name of the grade scale.
 * @property country The country of the grade scale.
 * @property grades The list of grades in the grade scale.
 */
@Serializable
data class GradeScaleDTO(
    val gradeScaleName: String,
    val country: Country,
    val grades: List<GradeDTO>,
    /** Page the values were read from. Optional: older entries have none, and this is remote text, so check it before use. */
    val source: String? = null,
    /** Day the values were compared with [source], `yyyy-MM-dd`. */
    val checked: String? = null,
)
