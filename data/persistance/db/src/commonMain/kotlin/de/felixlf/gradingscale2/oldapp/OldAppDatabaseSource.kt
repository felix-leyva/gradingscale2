package de.felixlf.gradingscale2.oldapp

import app.cash.sqldelight.db.SqlDriver

/** The database of the replaced app. It is only ever read through a copy, so nothing done with it reaches the file. */
internal interface OldAppDatabaseSource {
    fun exists(): Boolean

    /** Runs [read] on a copy of the database, with its write-ahead log, and removes the copy. */
    suspend fun <T> withCopy(read: suspend (SqlDriver) -> T): T
}
