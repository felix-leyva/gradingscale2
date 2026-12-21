package de.felixlf.gradingscale2.entities.features.classes.students

/** A class next to the student: a chip with × or an "Add to a class" option. */
internal data class StudentClassChip(val classId: String, val name: String) {
    val isNameMissing: Boolean = name.isBlank()
}
