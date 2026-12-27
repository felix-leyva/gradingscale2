package de.felixlf.gradingscale2.db

/** One row of `grade_scale` with its grades in stored order. */
internal data class StoredScale(val id: String, val name: String, val grades: List<StoredGrade>, val totalPoints: Double = 10.0)
