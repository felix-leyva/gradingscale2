package de.felixlf.gradingscale2.entities.sync

import arrow.core.Either
import arrow.core.raise.catch
import arrow.core.raise.either
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject

/**
 * Content kept in `sync_row.body`: the whole `v` of a rubric (also the base of the three-way merge, #112) and of a class.
 * Their tombstones must carry it, but the local row is gone by then. Null for all others.
 */
object SyncBase {
    fun of(item: SyncItem): String? = of(item.key.collection, SyncContentCodec.encode(item))

    /** The same for a `v` as it was sent. */
    fun of(collection: SyncCollectionType, content: JsonObject): String? = if (isKept(collection)) content.toString() else null

    /** Whether a deleted row of [collection] keeps its content, on the server and in `sync_row`: an evaluation can need it back. */
    fun isKept(collection: SyncCollectionType): Boolean = when (collection) {
        SyncCollectionType.Rubrics,
        SyncCollectionType.Classes,
        -> true
        SyncCollectionType.GradeScales,
        SyncCollectionType.Grades,
        SyncCollectionType.Students,
        SyncCollectionType.ClassMembers,
        SyncCollectionType.Evaluations,
        SyncCollectionType.RosterRows,
        SyncCollectionType.CriterionGrades,
        -> false
    }

    /** The `v` as it was; null if the stored text is damaged. */
    fun content(base: String): JsonObject? =
        catch({ syncJson.parseToJsonElement(base) as? JsonObject }) { _: SerializationException -> null }

    fun read(key: RowKey, base: String): Either<DecodeProblem, SyncItem> = either {
        SyncRowDecoder.item(key, content(base)).bind()
    }
}
