package de.felixlf.gradingscale2.oldapp

import java.io.File

/**
 * Copies an SQLite database that no one has open. The write-ahead log or rollback journal go along: the old app usually
 * ended without a checkpoint, and then its latest changes are only there.
 */
internal fun copyDatabaseFiles(from: File, to: File) {
    from.copyTo(to, overwrite = true)
    listOf("-wal", "-journal")
        .map { File(from.path + it) to File(to.path + it) }
        .filter { (source, _) -> source.exists() }
        .forEach { (source, target) -> source.copyTo(target, overwrite = true) }
}
