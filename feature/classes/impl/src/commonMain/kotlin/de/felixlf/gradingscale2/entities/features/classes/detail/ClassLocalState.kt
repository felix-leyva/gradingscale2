package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsDraft

/** View-independent state the UIModel owns. [nameDraft] null = untouched (the stored name shows). */
internal data class ClassLocalState(
    val classId: String? = null,
    val nameDraft: String? = null,
    val quickQuery: String = "",
    val isBusy: Boolean = false,
    /** A quick add is being written: further adds are ignored until it finishes (no duplicate new students). */
    val isAdding: Boolean = false,
    /** The Add students window's draft; Load(otherId) replaces the whole state, so a draft never leaks to another class. */
    val addStudents: AddStudentsDraft = AddStudentsDraft(),
)
