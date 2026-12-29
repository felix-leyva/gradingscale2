package de.felixlf.gradingscale2.db.restore

import kotlinx.serialization.json.JsonElement

/** The owner's way to the database, past the rules. */
internal interface AccountAdmin {
    fun read(path: String): JsonElement

    /** One commit from the root, with the server's time. JsonNull removes a value. */
    fun update(values: Map<String, JsonElement>)
}
