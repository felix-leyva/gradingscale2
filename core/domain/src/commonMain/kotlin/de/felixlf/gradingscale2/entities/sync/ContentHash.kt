package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Tells whether a row's content differs from what was last synced, so that a save which changes nothing sends nothing.
 *
 * The same content gives the same hash on every platform and after an app update: object keys are sorted, `null`
 * fields are left out (a new optional field keeps old hashes), and numbers count by their bits, because platforms
 * print doubles differently and the server returns `1` for `1.0`. For items [SyncRowEncoder] accepts.
 */
object ContentHash {
    fun of(item: SyncItem): String = Fnv1a64.hex(canonical(SyncContentCodec.tree(item)))

    internal fun canonical(element: JsonElement): String = when (element) {
        is JsonObject ->
            element.entries
                .filterNot { it.value is JsonNull }
                .sortedBy { it.key }
                .joinToString(",", "{", "}") { "${JsonPrimitive(it.key)}:${canonical(it.value)}" }
        is JsonArray -> element.joinToString(",", "[", "]") { canonical(it) }
        is JsonPrimitive -> if (element.isString) element.toString() else canonicalLiteral(element.content)
    }

    /** Adding `0.0` turns `-0.0` into `0.0`. */
    private fun canonicalLiteral(literal: String): String =
        literal.toDoubleOrNull()?.let { "n" + (it + 0.0).toRawBits().toString(16) } ?: literal
}
