package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * The body of the `PATCH` under `/users/{uid}` which stores that the teacher accepted the terms for students' data. It
 * leaves `meta/lastWrite` out, because no other device has anything to download afterwards.
 */
object StudentDataTermsEncoder {
    fun body(version: Int): String = buildJsonObject {
        putJsonObject("meta/terms") {
            put("v", version)
            put("at", SyncBatchEncoder.serverTime)
        }
    }.toString()
}
