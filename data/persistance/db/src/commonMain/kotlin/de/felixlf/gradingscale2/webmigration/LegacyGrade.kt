package de.felixlf.gradingscale2.webmigration

import kotlinx.serialization.Serializable

/** [de.felixlf.gradingscale2.entities.models.Grade] as stored, without its `require`. */
@Serializable
internal data class LegacyGrade(
    val namedGrade: String = "",
    val percentage: Double = 0.0,
    val idOfGradeScale: String = "",
    val nameOfScale: String,
    val uuid: String,
)
