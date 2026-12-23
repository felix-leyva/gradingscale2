package de.felixlf.gradingscale2.entities.features.rubric.students

/** Who "Start" / "Continue" opens: the first student in the grading order who is not finished. */
internal data class NextStudent(
    val studentId: String,
    val name: String,
)
