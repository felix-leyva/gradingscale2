package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.sync.RubricArrivals
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

/** Notices and names only word the note, so one that cannot be read never stops the editor. */
internal class EditorSyncImpl(
    private val arrivals: RubricArrivals,
    private val notices: SyncNotices,
    private val devices: AccountDevices,
) : EditorSync {
    override val isOn: Boolean = true

    override fun changesOf(rubricId: String): Flow<String> =
        arrivals.observe().filter { it.rubricId == rubricId }.map { it.deviceId }

    override suspend fun combinedNotices(rubricId: String): ImmutableSet<Long> = notices.observe()
        .catch { }
        .firstOrNull()
        .orEmpty()
        .filterIsInstance<SyncNotice.RubricCombined>()
        .filter { it.subject.collection == SyncCollectionType.Rubrics && it.subject.components.first() == rubricId }
        .map { it.id }
        .toImmutableSet()

    override suspend fun deviceName(deviceId: String): String? = devices.observe()
        .catch { }
        .firstOrNull()
        ?.others
        .orEmpty()
        .firstOrNull { it.id == deviceId }
        ?.name
        ?.takeIf(String::isNotBlank)

    /** A failed write leaves the entry in the list "What sync changed", where it can be confirmed again. */
    override suspend fun confirmNotices(ids: Set<Long>) {
        if (ids.isNotEmpty()) notices.markSeen(ids)
    }
}
