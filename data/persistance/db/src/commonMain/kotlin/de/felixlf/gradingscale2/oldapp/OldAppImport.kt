package de.felixlf.gradingscale2.oldapp

/**
 * Brings over the data of the app that this one replaces on Google Play ("Grading Scale", up to version 0.17). Both have
 * the same package, so its database is still in the app's folder after the update. Android only.
 */
fun interface OldAppImport {
    /** Copies once. It never changes the old database, and a [OldAppImportResult.Failed] run leaves nothing behind. */
    suspend fun run(): OldAppImportResult
}
