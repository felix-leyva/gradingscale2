package de.felixlf.gradingscale2.entities.sync

import arrow.core.Either
import arrow.core.raise.catch
import arrow.core.raise.either
import kotlinx.serialization.SerializationException

/**
 * Content kept in `sync_row.body`: the whole `v` of a rubric (base of the three-way merge, #112) and of a class (its
 * tombstone must carry it, but the local row is gone by then). Null for all others.
 */
object SyncBase {
    fun of(item: SyncItem): String? = when (item) {
        is SyncItem.Rubric,
        is SyncItem.SchoolClass,
        -> SyncContentCodec.encode(item).toString()
        is SyncItem.GradeScale,
        is SyncItem.Grade,
        is SyncItem.Student,
        is SyncItem.ClassMember,
        is SyncItem.Evaluation,
        is SyncItem.RosterRow,
        is SyncItem.CriterionGrade,
        -> null
    }

    fun read(key: RowKey, base: String): Either<DecodeProblem, SyncItem> = either {
        val content = catch({ syncJson.parseToJsonElement(base) }) { _: SerializationException -> raise(DecodeProblem.MALFORMED) }
        SyncRowDecoder.item(key, content).bind()
    }
}
