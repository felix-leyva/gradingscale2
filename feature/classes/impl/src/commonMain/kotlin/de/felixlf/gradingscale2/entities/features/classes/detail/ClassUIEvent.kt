package de.felixlf.gradingscale2.entities.features.classes.detail

internal sealed interface ClassUIEvent {
    /** Archive / Delete succeeded: the phone pops, the desktop asks the list to select the next class. */
    data class Closed(val reason: CloseReason) : ClassUIEvent

    data class ClassCreated(val classId: String) : ClassUIEvent

    enum class CloseReason { Archived, Deleted }
}
