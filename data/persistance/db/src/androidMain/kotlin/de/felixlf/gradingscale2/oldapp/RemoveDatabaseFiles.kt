package de.felixlf.gradingscale2.oldapp

import java.io.File

/**
 * Removes an SQLite database that no one has open, with the files SQLite keeps beside it: they hold data too, also when the
 * database itself is gone already. False if one of them is left.
 */
internal fun removeDatabaseFiles(database: File): Boolean =
    listOf("", "-wal", "-shm", "-journal")
        .map { File(database.path + it) }
        .filterNot { !it.exists() || it.delete() }
        .isEmpty()
