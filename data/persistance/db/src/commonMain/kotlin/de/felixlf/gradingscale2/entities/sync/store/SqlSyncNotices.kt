package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import arrow.core.Option
import de.felixlf.gradingscale2.SyncNoticeQueries
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class SqlSyncNotices(
    private val queries: SyncNoticeQueries,
    private val reader: StoredNoticeReader,
    private val setAsideGrades: SqlSetAsideGrades,
    private val changes: LocalChanges,
    private val dispatcherProvider: DispatcherProvider,
) : SyncNotices {
    /** Every local save and every page of a pull writes one of these tables, so equal lists are held back. */
    override fun observe(): Flow<ImmutableList<SyncNotice>> = queries.observeNoticeTables()
        .asFlow()
        .map { queries.transactionWithResult { reader.read() } }
        .distinctUntilChanged()
        .map { it.toSyncNotices() }
        .flowOn(dispatcherProvider.io)

    override suspend fun markSeen(ids: Set<Long>): Option<Unit> = writing { ids.forEach { markSeen(it) } }

    private suspend fun markSeen(id: Long) {
        val notice = queries.selectNoticeById(id).awaitAsOneOrNull() ?: return
        if (notice.kind == NoticeKind.GRADES_SET_ASIDE.name) queries.markNoticeSeen(id) else queries.removeNotice(id)
    }

    override suspend fun deleteSetAsideGrades(noticeId: Long, grades: Set<RowKey>): Option<Unit> = writing {
        val rubricId = rubricOfSetAside(noticeId)
        failTransactionUnless(rubricId != null) { "The list of the grades is out of date" }
        val (listed, others) = setAsideGrades.all().filter { it.rubricId == rubricId }.partition { it.grade.key in grades }
        listed.forEach { setAsideGrades.remove(it.grade.key) }
        if (others.isEmpty()) queries.deleteNotice(noticeId)
    }

    private suspend fun rubricOfSetAside(noticeId: Long): String? = queries.selectNoticeById(noticeId).awaitAsOneOrNull()
        ?.takeIf { it.kind == NoticeKind.GRADES_SET_ASIDE.name }
        ?.let { RowKeyCodec.decode(it.subject).getOrNull() }
        ?.components?.first()

    override suspend fun tryAgain(key: RowKey): Option<Unit> = writing {
        failTransactionUnless(changes.unsent(key) == SyncableStatus.FAILED) { "The change is not refused any more" }
        changes.mark(key)
    }

    private suspend fun writing(block: suspend () -> Unit): Option<Unit> =
        withContext(dispatcherProvider.io) { Option.catch { queries.transaction { block() } } }
}
