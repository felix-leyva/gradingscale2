package de.felixlf.gradingscale2.entities.features.classes.detail

internal sealed interface ClassUIEvent {
    /**
     * Archive / Delete of [classId] succeeded: the phone pops, the desktop asks the list to select the next class. The id
     * is needed because the event can wait until the pane is shown again, then with another class.
     */
    data class Closed(val classId: String, val reason: CloseReason) : ClassUIEvent

    data class ClassCreated(val classId: String) : ClassUIEvent

    enum class CloseReason { Archived, Deleted }
}
