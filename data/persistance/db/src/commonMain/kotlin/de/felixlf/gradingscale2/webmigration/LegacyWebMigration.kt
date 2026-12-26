package de.felixlf.gradingscale2.webmigration

import app.cash.sqldelight.db.SqlDriver
import arrow.core.Either
import arrow.core.raise.either
import de.felixlf.gradingscale2.Database

/** Copies the data of the web app's localStorage documents into SQLite. It only reads the documents. */
internal class LegacyWebMigration(
    private val driver: SqlDriver,
    private val database: Database,
    private val reader: LegacyWebReader,
    private val writer: LegacyWebWriter,
) {
    /**
     * Copies once. Rows and marker commit together, so a closed tab or a full disk leaves nothing behind and the next
     * start tries again. [readText] is not called when the marker is already there.
     */
    suspend fun migrate(readText: () -> LegacyWebText): Either<LegacyMigrationError, LegacyMigrationOutcome> = either {
        val marker = LegacyMigrationMarker(driver)
        // The first query: the driver creates or upgrades the schema here.
        val isDone = Either.catch { marker.isSet() }
            .mapLeft { LegacyMigrationError.OpenFailed(it.causeName()) }
            .bind()
        if (isDone) return@either LegacyMigrationOutcome.AlreadyDone
        val text = Either.catch { readText() }.mapLeft(::writeFailed).bind()
        val rows = Either.catch { reader.read(text) }.mapLeft(::writeFailed).bind().bind()
        Either.catch { copy(rows, text, marker) }.mapLeft(::writeFailed).bind()
        LegacyMigrationOutcome.Copied(rows.skippedItems)
    }

    private suspend fun copy(rows: LegacyWebRows, text: LegacyWebText, marker: LegacyMigrationMarker) {
        database.transaction {
            writer.write(rows)
            marker.set(rows, text)
        }
    }

    private fun writeFailed(error: Throwable) = LegacyMigrationError.WriteFailed(error.causeName())

    private fun Throwable.causeName(): String = this::class.simpleName.orEmpty()
}
