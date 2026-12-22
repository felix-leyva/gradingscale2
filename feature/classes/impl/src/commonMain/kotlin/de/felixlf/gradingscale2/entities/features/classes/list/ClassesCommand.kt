package de.felixlf.gradingscale2.entities.features.classes.list

internal sealed interface ClassesCommand {
    data class Select(val selection: ClassesSelection) : ClassesCommand

    /**
     * Desktop after the open class was archived or deleted: the first other active class A–Z, else All students. Ignored
     * when something else was selected meanwhile.
     */
    data class SelectNextActive(val excludingClassId: String) : ClassesCommand

    /**
     * [copyFromClassId] null = start empty. The use case stores the name trimmed; blank is allowed (spec §5.6).
     * [announce] false = no success snackbar (New class opened from "New evaluation"); a failure is always shown.
     */
    data class CreateClass(val name: String, val copyFromClassId: String?, val announce: Boolean = true) : ClassesCommand
}
