package de.felixlf.gradingscale2.entities.sync

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.catch
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/** Never throws: a wrong row must not stop the rows after it. */
object SyncRowDecoder {
    /** Left only when the envelope itself is unreadable; see [ServerRow.content] for everything else. */
    fun decode(rowKey: String, row: JsonElement): Either<DecodeProblem, ServerRow> = either {
        val source = ensureNotNull(row as? JsonObject) { DecodeProblem.BAD_ENVELOPE }
        val envelope = catch({ syncJson.decodeFromJsonElement(RowEnvelope.serializer(), source) }) { _: IllegalArgumentException ->
            raise(DecodeProblem.BAD_ENVELOPE)
        }
        ServerRow(
            rowKey = rowKey,
            schema = envelope.schema,
            rev = envelope.rev,
            updatedAt = envelope.updatedAt,
            deletedAt = envelope.deletedAt,
            by = envelope.by,
            content = content(rowKey, envelope),
            source = source,
        )
    }

    private fun content(rowKey: String, envelope: RowEnvelope): Either<DecodeProblem, SyncItem?> = either {
        val key = decodedKey(rowKey)
        ensure(envelope.collection == key.collection.wireName) { DecodeProblem.KEY_MISMATCH }
        val isTombstone = envelope.deletedAt != null
        val content = envelope.content.takeUnless { it is JsonNull }
        if (isTombstone && (content == null || key.collection != SyncCollectionType.Classes)) return@either null
        item(key, content).bind()
    }

    /** The `v` of the row [key], checked. */
    internal fun item(key: RowKey, content: JsonElement?): Either<DecodeProblem, SyncItem> = either {
        val item = decodedItem(key.collection, ensureNotNull(content as? JsonObject) { DecodeProblem.MALFORMED })
        ensure(item.key == key) { DecodeProblem.KEY_MISMATCH }
        ensure(SyncItemValidator.isValid(item)) { DecodeProblem.INVALID_VALUE }
        item
    }

    private fun Raise<DecodeProblem>.decodedKey(rowKey: String): RowKey = RowKeyCodec.decode(rowKey)
        .mapLeft { if (it == KeyProblem.UNKNOWN_COLLECTION) DecodeProblem.UNKNOWN_COLLECTION else DecodeProblem.BAD_KEY }
        .bind()

    private fun Raise<DecodeProblem>.decodedItem(collection: SyncCollectionType, content: JsonObject): SyncItem =
        catch({ SyncContentCodec.decode(collection, content) }) { e: IllegalArgumentException ->
            raise(if (e is SerializationException) DecodeProblem.MALFORMED else DecodeProblem.INVALID_VALUE)
        }
}
