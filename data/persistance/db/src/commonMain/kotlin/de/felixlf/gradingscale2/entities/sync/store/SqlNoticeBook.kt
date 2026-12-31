package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import arrow.core.getOrElse
import de.felixlf.gradingscale2.SyncNoticeQueries
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec

internal class SqlNoticeBook(
    private val queries: SyncNoticeQueries,
    private val localRows: LocalRows,
    private val gradesWithoutLevel: GradesWithoutLevel,
    private val deletedScaleUse: DeletedScaleUse,
) : NoticeBook {
    override suspend fun put(notice: NewNotice, deviceId: String?) {
        val subject = RowKeyCodec.encode(notice.subject).getOrElse { error("The subject cannot be stored: $it") }
        when (val body = NoticeBody.of(notice)) {
            is NoticeBody.RubricCombined -> putCombined(subject, body, deviceId)
            is NoticeBody.LevelsGone -> putLevelsGone(notice.subject, subject, body, deviceId)
            else -> replace(subject, body, deviceId)
        }
    }

    override suspend fun settle() {
        queries.selectLevelsGone().awaitAsList().forEach { settleLevelsGone(it.id, it.subject, it.body) }
        queries.selectScaleGone().awaitAsList().forEach { settleScaleGone(it.id, it.subject, it.body) }
        queries.selectRubricsBack().awaitAsList().forEach { settleRubricBack(it.id, it.subject) }
    }

    /** One that cannot be read says nothing any more and is replaced. */
    private suspend fun putCombined(subject: String, body: NoticeBody.RubricCombined, deviceId: String?) {
        val stored = queries.selectNoticeOf(body.kind.name, subject).awaitAsOneOrNull()
        val earlier = stored?.let { NoticeBodyJson.read(it.body) } as? NoticeBody.RubricCombined
        when {
            earlier == null -> replace(subject, body, deviceId)
            else -> replace(subject, body.including(earlier), deviceId.takeIf { it == stored.device_id })
        }
    }

    /** Keys of the unseen notice that the rubric has again are dropped, and if none is left its device no longer counts. */
    private suspend fun putLevelsGone(rubricKey: RowKey, subject: String, body: NoticeBody.LevelsGone, deviceId: String?) {
        val stored = queries.selectNoticeOf(body.kind.name, subject).awaitAsOneOrNull()
        val earlier = stored?.let { NoticeBodyJson.read(it.body) } as? NoticeBody.LevelsGone
        if (earlier == null) return replace(subject, body, deviceId)
        val stillGone = earlier.levelKeys - gradesWithoutLevel.levelKeysOf(rubricKey).orEmpty()
        val device = deviceId.takeIf { stillGone.isEmpty() || it == stored.device_id }
        replace(subject, body.copy(levelKeys = stillGone + body.levelKeys), device)
    }

    /** What cannot be read is left alone: it says nothing, and a throw would stop the others from being settled. */
    private suspend fun settleLevelsGone(id: Long, subject: String, text: String) {
        val rubricKey = RowKeyCodec.decode(subject).getOrNull() ?: return
        val body = NoticeBodyJson.read(text) as? NoticeBody.LevelsGone ?: return
        if (localRows.read(rubricKey) == LocalRow.Gone) {
            queries.deleteNotice(id)
            return
        }
        val present = gradesWithoutLevel.levelKeysOf(rubricKey) ?: return
        val stillGone = body.levelKeys - present
        when {
            gradesWithoutLevel.count(rubricKey, stillGone) == 0 -> queries.deleteNotice(id)
            stillGone != body.levelKeys -> queries.updateNoticeBody(NoticeBodyJson.write(body.copy(levelKeys = stillGone)), id)
        }
    }

    private suspend fun settleScaleGone(id: Long, subject: String, text: String) {
        val rubricKey = RowKeyCodec.decode(subject).getOrNull() ?: return
        val body = NoticeBodyJson.read(text) as? NoticeBody.ScaleGone ?: return
        if (deletedScaleUse.isOver(rubricKey, body.gradeScaleId)) queries.deleteNotice(id)
    }

    /** A rubric that is gone has no evaluations either. */
    private suspend fun settleRubricBack(id: Long, subject: String) {
        val rubricKey = RowKeyCodec.decode(subject).getOrNull() ?: return
        if (!queries.hasEvaluationOfRubric(rubricKey.components.first()).awaitAsOne()) queries.deleteNotice(id)
    }

    private suspend fun replace(subject: String, body: NoticeBody, deviceId: String?) {
        queries.replaceNotice(body.kind.name, subject, NoticeBodyJson.write(body), deviceId)
    }
}
