package de.felixlf.gradingscale2.db

/**
 * The [file] in the browser's private file system and the Web [lock] around it. A development build has its own (#374),
 * because both can run at one address. The production names must never change: the data of the web app lies there.
 */
internal class WebDatabaseNames(isDevelopment: Boolean) {
    val file = if (isDevelopment) "gradingscale-dev.db" else "gradingscale.db"
    val lock = if (isDevelopment) "gradingscale-db-dev" else "gradingscale-db"
}
