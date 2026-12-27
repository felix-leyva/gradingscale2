package de.felixlf.gradingscale2.entities.features.export

/** Why: the words after saving differ, and only a folder can be shown. */
sealed interface SavedPlace {
    /** The teacher chose it in a dialog of the system. */
    data object Chosen : SavedPlace

    /** A browser reports neither cancel nor failure; this only says a download started. */
    data object Downloads : SavedPlace

    /** Another app took the files over; the system does not tell which one or what it did with them. */
    data object Shared : SavedPlace

    data class Folder(
        val firstFile: String,
    ) : SavedPlace {
        /** Without the path: it names the user of the computer. */
        override fun toString(): String = "Folder"
    }
}
