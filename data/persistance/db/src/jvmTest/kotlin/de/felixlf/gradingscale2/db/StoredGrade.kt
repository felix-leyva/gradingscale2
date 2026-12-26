package de.felixlf.gradingscale2.db

/** One row of `grade`, without its scale. */
internal data class StoredGrade(val uuid: String, val name: String, val percentage: Double)
