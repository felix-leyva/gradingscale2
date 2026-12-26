package de.felixlf.gradingscale2.webmigration

import kotlinx.serialization.Serializable

/**
 * [de.felixlf.gradingscale2.entities.models.GradeScale] as stored, without its `require`s: a damaged scale is copied as
 * rows, which the SQL reads hide and keep like on the other platforms.
 */
@Serializable
internal data class LegacyGradeScale(
    val id: String,
    val gradeScaleName: String,
    val totalPoints: Double,
    val grades: List<LegacyGrade>,
)
