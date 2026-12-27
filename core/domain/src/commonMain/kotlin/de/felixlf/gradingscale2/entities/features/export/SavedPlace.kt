package de.felixlf.gradingscale2.entities.features.export

/** Why: the app must not claim more than the platform tells it. */
enum class SavedPlace {
    /** The teacher chose it in a dialog of the system. */
    Chosen,

    /** A browser reports neither cancel nor failure; this only says a download started. */
    Downloads,

    /** Another app took the file over; the system does not tell which one or what it did with it. */
    Shared,
}
