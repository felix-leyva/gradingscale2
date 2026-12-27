package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import arrow.core.getOrElse
import arrow.core.raise.catch
import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.SyncApplyQueries
import de.felixlf.gradingscale2.SyncRowsQueries
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** In `sync_parked` with a key of its own, so that the server's row of the same cell can be parked beside it. */
internal class SqlSetAsideGrades(
    private val applyQueries: SyncApplyQueries,
    private val rowsQueries: SyncRowsQueries,
    private val classesQueries: ClassesQueries,
) : SetAsideGrades {
    override suspend fun put(grade: SetAsideGrade) {
        val rowKey = rowKeyOf(grade.grade.key)
        val body = json.encodeToString(SetAsideGradeBody.serializer(), SetAsideGradeBody.of(grade))
        val reason = ParkReason.LOST_CRITERION.name
        val updatedRows = applyQueries.updateParkedRow(NO_REV, body, reason, NO_APP_VERSION, rowKey)
        if (updatedRows == 0L) applyQueries.insertParkedRow(rowKey, NO_REV, body, reason, NO_APP_VERSION)
    }

    override suspend fun all(): ImmutableList<SetAsideGrade> =
        applyQueries.selectSetAsideBodies().awaitAsList().mapNotNull(::read).toImmutableList()

    /** The teacher has deleted it. */
    suspend fun remove(key: RowKey) {
        applyQueries.deleteParkedRow(rowKeyOf(key))
    }

    /** By the key and not by the content, so that a damaged one goes too. */
    override suspend fun removeWithoutOwner() {
        val rowKeys = applyQueries.selectSetAsideKeys().awaitAsList()
        val keys = rowKeys.mapNotNull { rowKey -> keyOf(rowKey)?.let { rowKey to it } }
        val goneEvaluations = keys.map { (_, key) -> key.components[EVALUATION] }.distinct().filterNot { isEvaluationStored(it) }
        val goneStudents = keys.map { (_, key) -> key.components[STUDENT] }.distinct().filterNot { isStudentStored(it) }
        keys.filter { (_, key) -> key.components[EVALUATION] in goneEvaluations || key.components[STUDENT] in goneStudents }
            .forEach { (rowKey, _) -> applyQueries.deleteParkedRow(rowKey) }
    }

    private suspend fun isEvaluationStored(id: String): Boolean = rowsQueries.selectEvaluationRow(id).awaitAsOneOrNull() != null

    private suspend fun isStudentStored(id: String): Boolean = classesQueries.selectStudentById(id).awaitAsOneOrNull() != null

    private fun rowKeyOf(key: RowKey): String =
        PREFIX + RowKeyCodec.encode(key).getOrElse { error("The key of the grade cannot be stored: $it") }

    private fun keyOf(rowKey: String): RowKey? = RowKeyCodec.decode(rowKey.removePrefix(PREFIX)).getOrNull()

    private fun read(body: String): SetAsideGrade? = catch({
        json.decodeFromString(SetAsideGradeBody.serializer(), body).toSetAsideGrade()
    }) { _: SerializationException -> null }

    private companion object {
        /** `:` occurs in no server key. */
        const val PREFIX = "lost:"

        /** The columns are NOT NULL, and a local grade has neither. */
        const val NO_REV = 0L
        const val NO_APP_VERSION = ""

        /** Places in the key of a grade. */
        const val EVALUATION = 0
        const val STUDENT = 1

        /** A damaged percentage can be infinite and must not stop the pull. */
        val json = Json {
            ignoreUnknownKeys = true
            allowSpecialFloatingPointValues = true
        }
    }
}
