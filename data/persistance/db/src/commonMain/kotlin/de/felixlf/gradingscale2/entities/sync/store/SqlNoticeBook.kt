package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import arrow.core.getOrElse
import de.felixlf.gradingscale2.SyncNoticeQueries
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec

internal class SqlNoticeBook(private val queries: SyncNoticeQueries) : NoticeBook {
    override suspend fun put(notice: NewNotice, deviceId: String?) {
        val subject = RowKeyCodec.encode(notice.subject).getOrElse { error("The subject cannot be stored: $it") }
        when (val body = NoticeBody.of(notice)) {
            is NoticeBody.RubricCombined -> putCombined(subject, body, deviceId)
            else -> replace(subject, body, deviceId)
        }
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

    private suspend fun replace(subject: String, body: NoticeBody, deviceId: String?) {
        queries.replaceNotice(body.kind.name, subject, NoticeBodyJson.write(body), deviceId)
    }
}
