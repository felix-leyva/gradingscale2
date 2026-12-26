package de.felixlf.gradingscale2.store

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The id of a stored item that could not be decoded, when at least that much of it is readable. */
internal fun JsonElement.storedId(): String? =
    ((this as? JsonObject)?.get("id") as? JsonPrimitive)?.takeIf { it.isString }?.content
