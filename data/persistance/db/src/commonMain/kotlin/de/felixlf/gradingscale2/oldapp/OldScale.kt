package de.felixlf.gradingscale2.oldapp

/** A `GradeScale` row. [gradesKey] is its `gradeScaleId`: the first name it had, which its grades point at. */
internal data class OldScale(val id: String, val name: String, val gradesKey: String)
