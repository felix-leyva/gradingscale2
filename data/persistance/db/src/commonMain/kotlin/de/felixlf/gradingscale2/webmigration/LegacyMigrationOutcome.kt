package de.felixlf.gradingscale2.webmigration

internal sealed interface LegacyMigrationOutcome {
    data object AlreadyDone : LegacyMigrationOutcome

    data class Copied(val skippedItems: Int) : LegacyMigrationOutcome
}
