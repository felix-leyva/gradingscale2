package de.felixlf.gradingscale2.entities.sync

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Never throws, so that one bad local row cannot spoil a whole batch. */
object SyncRowEncoder {
    private val parentFields = listOf("p1", "p2", "p3")

    fun encode(item: SyncItem): Either<EncodeProblem, WireRow> = either {
        ensure(SyncItemValidator.isValid(item)) { EncodeProblem.INVALID_VALUE }
        val key = encodedKey(item.key)
        val parents = item.parents.map { encodedKey(it) }
        val fields = buildJsonObject {
            put("c", item.key.collection.wireName)
            put("s", item.key.collection.schema)
            put("deletedAt", JsonNull)
            parentFields.forEachIndexed { index, name -> put(name, parents.getOrNull(index)) }
            put("v", SyncContentCodec.encode(item))
        }
        WireRow(key, fields)
    }

    private fun Raise<EncodeProblem>.encodedKey(key: RowKey): String = RowKeyCodec.encode(key)
        .mapLeft { if (it == KeyProblem.TOO_LONG) EncodeProblem.KEY_TOO_LONG else EncodeProblem.KEY_UNENCODABLE }
        .bind()
}
