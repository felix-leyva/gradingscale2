package de.felixlf.gradingscale2.entities.features.classes.list

/** View-independent state the UIModel owns; [requestedSelection] null = nothing chosen yet (first active class). */
internal data class ClassesLocalState(
    val requestedSelection: ClassesSelection? = null,
    val isCreating: Boolean = false,
)
