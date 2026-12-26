package de.felixlf.gradingscale2.startup

/** Why the app is not shown yet. Only the web app has to open its data before the first screen. */
internal enum class StartupStatus {
    Loading,
    OpenElsewhere,
    CannotStore,
    OpenFailed,
    MigrationFailed,
}
