package de.felixlf.gradingscale2.db

import arrow.core.Either
import de.felixlf.gradingscale2.storage.StorageUtils
import de.felixlf.gradingscale2.storage.WasmJsStorage
import de.felixlf.gradingscale2.webmigration.LegacyMigrationError
import de.felixlf.gradingscale2.webmigration.LegacyWebMigration
import de.felixlf.gradingscale2.webmigration.LegacyWebText
import io.github.aakira.napier.Napier

/** [migration] is lazy, so that neither it nor the driver it needs exists before the lock and the storage check. */
internal class WebDatabaseOpenerImpl(
    private val migration: Lazy<LegacyWebMigration>,
) : WebDatabaseOpener {
    override suspend fun open(onOpenElsewhere: () -> Unit, onLockAcquired: () -> Unit): WebDatabaseState {
        if (!acquireDatabaseTabLock(onOpenElsewhere)) return WebDatabaseState.CannotStore
        onLockAcquired()
        if (!canStoreDatabase()) return WebDatabaseState.CannotStore
        return Either.catch { migration.value }.fold(
            ifLeft = {
                Napier.e { "The database could not be opened: ${it::class.simpleName}" }
                WebDatabaseState.OpenFailed
            },
            ifRight = { migrate(it) },
        )
    }

    private suspend fun migrate(migration: LegacyWebMigration): WebDatabaseState =
        migration.migrate(::readLegacyText).fold(
            ifLeft = {
                Napier.e { "The stored data could not be moved: $it" }
                if (it is LegacyMigrationError.OpenFailed) WebDatabaseState.OpenFailed else WebDatabaseState.MigrationFailed
            },
            ifRight = {
                Napier.i { "Stored data: $it" }
                reportOldBackups()
                requestPersistentStorage()
                WebDatabaseState.Ready
            },
        )

    /** Reads with getItem only: the codec of the former web stores renames what it cannot decode. */
    private fun readLegacyText() = LegacyWebText(
        gradeScales = WasmJsStorage.getItem(StorageUtils.Keys.GRADE_SCALES),
        weightedGrades = WasmJsStorage.getItem(StorageUtils.Keys.WEIGHTED_GRADES),
        rubrics = WasmJsStorage.getItem(StorageUtils.Keys.RUBRICS),
    )

    /**
     * Backups of documents the former web stores could not decode are older than the current keys: importing them could
     * bring back data the user deleted. They stay where they are.
     */
    private fun reportOldBackups() {
        listOf(StorageUtils.Keys.GRADE_SCALES, StorageUtils.Keys.WEIGHTED_GRADES, StorageUtils.Keys.RUBRICS)
            .flatMap { listOf("${it}_corrupt", "${it}_corrupt_2") }
            .filter { key -> Either.catch { WasmJsStorage.getItem(key) != null }.getOrNull() == true }
            .forEach { key -> Napier.w { "$key is not imported and stays in localStorage" } }
    }
}
