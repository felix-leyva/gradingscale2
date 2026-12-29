package de.felixlf.gradingscale2.network.sharing

import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments

/** The REST addresses under `/shared/v1`. */
internal class RtdbSharedUrls(private val databaseUrl: String) {
    val root: String = node("shared", "v1.json")
    val switches: String = node("config", "sharing.json")

    fun index(type: SharedType): String = shared("index", "${type.wireName}.json")

    fun item(id: ShareId): String = shared("items", "${id.value}.json")

    fun createdAt(id: ShareId): String = shared("items", id.value, "createdAt.json")

    fun listed(id: ShareId): String = shared("items", id.value, "listed.json")

    fun sharerOf(id: ShareId): String = shared("items", id.value, "meta", "by.json")

    /** The code of [uid], which only that identity may read. */
    fun publisher(uid: String): String = shared("publishers", "$uid.json")

    fun owner(id: ShareId): String = shared("owners", "${id.value}.json")

    fun ownList(uid: String): String = shared("byOwner", "$uid.json")

    fun ownEntry(uid: String, id: ShareId): String = shared("byOwner", uid, "${id.value}.json")

    private fun shared(vararg segments: String): String = node("shared", "v1", *segments)

    private fun node(vararg segments: String): String =
        URLBuilder(databaseUrl).apply { appendPathSegments(segments.toList(), encodeSlash = true) }.buildString()
}
