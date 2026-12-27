package de.felixlf.gradingscale2.network.sync

import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments

/** The REST addresses of one account's nodes (architecture §6.1). */
internal class RtdbSyncUrls(private val databaseUrl: String, uid: String) {
    val user: String = node("users", "$uid.json")
    val meta: String = node("users", uid, "meta.json")
    val lastWrite: String = node("users", uid, "meta", "lastWrite.json")
    val rows: String = node("users", uid, "rows.json")
    val config: String = node("config", "sync.json")
    val accountState: String = node("accountState", "$uid.json")
    val deletionMarker: String = node("accountState", uid, "deleting.json")

    private fun node(vararg segments: String): String =
        URLBuilder(databaseUrl).apply { appendPathSegments(segments.toList(), encodeSlash = true) }.buildString()
}
