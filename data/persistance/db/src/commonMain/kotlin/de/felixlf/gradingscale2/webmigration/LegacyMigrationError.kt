package de.felixlf.gradingscale2.webmigration

/** Carries no exception or message: JSON and SQL messages can quote pupil names, and these end up in logs. */
internal sealed interface LegacyMigrationError {
    /** The database could not be opened or created, so nothing was read. */
    data class OpenFailed(val causeName: String) : LegacyMigrationError

    data class UnreadableStore(val store: LegacyStore) : LegacyMigrationError

    data class WriteFailed(val causeName: String) : LegacyMigrationError
}
