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
 * fields are left out (a new nullable field that is `null` keeps old hashes, a non-null default does not), numbers
 * count by their bits, because platforms print doubles differently and the server returns `1` for `1.0`, and lone
 * surrogates are escaped, because platforms replace them differently in UTF-8.
 */
object ContentHash {
    fun of(item: SyncItem): String = Fnv1a64.hex(canonical(SyncContentCodec.tree(item)))

    internal fun canonical(element: JsonElement): String = when (element) {
        is JsonObject ->
            element.entries
                .filterNot { it.value is JsonNull }
                .sortedBy { it.key }
                .joinToString(",", "{", "}") { "${quoted(JsonPrimitive(it.key))}:${canonical(it.value)}" }
        is JsonArray -> element.joinToString(",", "[", "]") { canonical(it) }
        is JsonPrimitive -> if (element.isString) quoted(element) else canonicalLiteral(element.content)
    }

    private fun quoted(string: JsonPrimitive): String {
        val text = string.toString()
        return text.indices.joinToString("") { index ->
            if (isLoneSurrogate(text, index)) "\\u" + text[index].code.toString(16) else text[index].toString()
        }
    }

    private fun isLoneSurrogate(text: String, index: Int): Boolean {
        val char = text[index]
        return when {
            char.isHighSurrogate() -> text.getOrNull(index + 1)?.isLowSurrogate() != true
            char.isLowSurrogate() -> text.getOrNull(index - 1)?.isHighSurrogate() != true
            else -> false
        }
    }

    /** Adding `0.0` turns `-0.0` into `0.0`. */
    private fun canonicalLiteral(literal: String): String =
        literal.toDoubleOrNull()?.let { "n" + (it + 0.0).toRawBits().toString(16) } ?: literal
}
