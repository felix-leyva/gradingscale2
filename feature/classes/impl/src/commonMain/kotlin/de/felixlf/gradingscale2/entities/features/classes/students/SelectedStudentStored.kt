package de.felixlf.gradingscale2.entities.features.classes.students

import de.felixlf.gradingscale2.entities.usecases.classes.StudentDetails

/** The stored details of the selected id; every variant carries its id so a previous student never shows. */
internal sealed interface SelectedStudentStored {
    data object None : SelectedStudentStored

    data class Loading(val studentId: String) : SelectedStudentStored

    /** [details] null = the student no longer exists (deleted). */
    data class Found(val studentId: String, val details: StudentDetails?) : SelectedStudentStored
}
