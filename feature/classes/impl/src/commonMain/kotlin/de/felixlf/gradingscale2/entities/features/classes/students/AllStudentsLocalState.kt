package de.felixlf.gradingscale2.entities.features.classes.students

import de.felixlf.gradingscale2.entities.features.classes.common.NameDraft

/**
 * View-independent state the UIModel owns. [nameDraft] null = untouched (the stored name shows). [confirmCount] is the
 * graded-evaluation count DeleteStudentUseCase asked to confirm (null = no confirmation open); the names in the
 * question are derived from the stored details, so they stay current.
 */
internal data class AllStudentsLocalState(
    val query: String = "",
    val selectedId: String? = null,
    val nameDraft: NameDraft? = null,
    val confirmCount: Int? = null,
    val isDeleting: Boolean = false,
)
