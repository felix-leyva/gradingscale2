package de.felixlf.gradingscale2.entities.features.classes.list

internal sealed interface ClassesUIEvent {
    /** Closes the New class overlay; the phone opens the class (async: no resumed guard), the desktop selected it. */
    data class ClassCreated(val classId: String) : ClassesUIEvent
}
