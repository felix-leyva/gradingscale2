package de.felixlf.gradingscale2.entities.usecases.sync

import arrow.core.Option
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow

/** The list of "What sync changed", set by the test. Nothing is written here. */
internal class FakeNotices : SyncNotices {
    val notices = MutableStateFlow(persistentListOf<SyncNotice>())

    override fun observe() = notices

    override suspend fun markSeen(ids: Set<Long>): Option<Unit> = error("not used")

    override suspend fun deleteSetAsideGrades(noticeId: Long, grades: Set<RowKey>): Option<Unit> = error("not used")

    override suspend fun tryAgain(key: RowKey): Option<Unit> = error("not used")
}
