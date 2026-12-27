package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsDraft
import de.felixlf.gradingscale2.entities.features.classes.common.NameDraft

/** View-independent state the UIModel owns. [nameDraft] null = untouched (the stored name shows). */
internal data class ClassLocalState(
    val classId: String? = null,
    /** Goes up with every Load of another class. A → B → A has the same id but is a new visit. */
    val visit: Int = 0,
    val nameDraft: NameDraft? = null,
    val quickQuery: String = "",
    /** How often an add cleared [quickQuery]: the screen may never see the query it cleared. */
    val quickQueryClears: Int = 0,
    val isBusy: Boolean = false,
    /** A quick add is being written: further adds are ignored until it finishes (no duplicate new students). */
    val isAdding: Boolean = false,
    /** The Add students window's draft; Load(otherId) replaces the whole state, so a draft never leaks to another class. */
    val addStudents: AddStudentsDraft = AddStudentsDraft(),
)
