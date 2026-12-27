package de.felixlf.gradingscale2.oldapp

/** A `Grade` row. [gradesKey] is its `nameOfScale`, the [OldScale.gradesKey] of its scale. */
internal data class OldGrade(val id: String, val name: String, val percentage: Double, val gradesKey: String)
