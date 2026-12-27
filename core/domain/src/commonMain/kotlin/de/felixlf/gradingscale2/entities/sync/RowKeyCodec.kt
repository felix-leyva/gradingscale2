package de.felixlf.gradingscale2.entities.sync

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.catch
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import kotlinx.collections.immutable.toImmutableList

/**
 * `collection~id~id`, because server keys must not contain `/` (student ids from migration 4 do) or `. $ # [ ]`.
 * `A–Z a–z 0–9 - _` stay, every other UTF-8 byte is `!XX`, an empty id is `!`. Only this canonical form decodes, so
 * one row never has two keys.
 */
object RowKeyCodec {
    private const val SEPARATOR = "~"
    private const val EMPTY_COMPONENT = "!"
    private const val ESCAPE = '!'
    private val token = Regex("[A-Za-z0-9_-]|![0-9A-F]{2}")

    /**
     * The server's 768 bytes are for the whole path, not for one key: less `users` 5, a uid of up to 128, `rows` 4, `v` 1
     * and 30 for a field name.
     */
    private const val MAX_KEY_BYTES = 600

    fun encode(key: RowKey): Either<KeyProblem, String> = either {
        val parts = listOf(key.collection.wireName) + key.components.map { encodeComponent(it) }
        val encoded = parts.joinToString(SEPARATOR)
        ensure(encoded.length <= MAX_KEY_BYTES) { KeyProblem.TOO_LONG }
        encoded
    }

    fun decode(encoded: String): Either<KeyProblem, RowKey> = either {
        ensure(encoded.length <= MAX_KEY_BYTES) { KeyProblem.TOO_LONG }
        val parts = encoded.split(SEPARATOR)
        val collection = ensureNotNull(SyncCollectionType.entries.find { it.wireName == parts.first() }) {
            KeyProblem.UNKNOWN_COLLECTION
        }
        val components = parts.drop(1)
        ensure(components.size == collection.keySize) { KeyProblem.MALFORMED }
        RowKey(collection, components.map { decodeComponent(it) }.toImmutableList())
    }

    private fun Raise<KeyProblem>.encodeComponent(id: String): String {
        if (id.isEmpty()) return EMPTY_COMPONENT
        val bytes = catch({ id.encodeToByteArray(throwOnInvalidSequence = true) }) { _: CharacterCodingException ->
            raise(KeyProblem.UNENCODABLE)
        }
        return bytes.joinToString(separator = "") { encodeByte(it) }
    }

    private fun encodeByte(byte: Byte): String {
        val code = byte.toInt() and 0xFF
        return if (isSafe(code.toChar())) code.toChar().toString() else ESCAPE + code.toString(16).uppercase().padStart(2, '0')
    }

    private fun Raise<KeyProblem>.decodeComponent(component: String): String {
        if (component == EMPTY_COMPONENT) return ""
        val tokens = token.findAll(component).map { it.value }.toList()
        ensure(component.isNotEmpty() && tokens.sumOf { it.length } == component.length) { KeyProblem.MALFORMED }
        val bytes = tokens.map { decodeToken(it) }.toByteArray()
        return catch({ bytes.decodeToString(throwOnInvalidSequence = true) }) { _: CharacterCodingException ->
            raise(KeyProblem.MALFORMED)
        }
    }

    private fun Raise<KeyProblem>.decodeToken(token: String): Byte {
        if (token.first() != ESCAPE) return token.first().code.toByte()
        val code = token.drop(1).toInt(16)
        ensure(!isSafe(code.toChar())) { KeyProblem.MALFORMED }
        return code.toByte()
    }

    private fun isSafe(char: Char): Boolean =
        char in 'A'..'Z' || char in 'a'..'z' || char in '0'..'9' || char == '-' || char == '_'
}
