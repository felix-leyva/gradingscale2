package de.felixlf.gradingscale2.db

/** How opening the web database ended. Only [Ready] may be followed by the app. */
enum class WebDatabaseState {
    Ready,
    CannotStore,
    OpenFailed,
    MigrationFailed,
}
