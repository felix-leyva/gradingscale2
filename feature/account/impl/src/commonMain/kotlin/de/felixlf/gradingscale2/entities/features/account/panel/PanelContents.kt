package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.device.AccountDeviceList
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.notice.SyncChange
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.notice.toSyncChanges
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * The devices and changes of the data on this device. A sign-out which keeps the data keeps both, so the next account must
 * not see them until the data is its own. The owner changes with a take-over, which moves [setup].
 */
internal class PanelContents(
    private val session: StateFlow<AccountSession>,
    private val setup: StateFlow<SyncSetupState>,
    private val notices: SyncNotices,
    private val devices: AccountDevices,
    private val localData: LocalDataDao,
) {
    fun observe(): Flow<PanelContent> = combine(
        session,
        setup,
        changes(),
        devices.observe().catch { emit(AccountDeviceList.Empty) },
    ) { session, _, changes, devices ->
        if (isDataOf(session)) PanelContent(changes, devices) else PanelContent(emptyList(), AccountDeviceList.Empty)
    }

    private fun changes(): Flow<List<SyncChange>?> = notices.observe()
        .map<_, List<SyncChange>?> { it.toSyncChanges() }
        .catch { emit(null) }

    /** An expired session can have lost its account: then it is most likely the owner's, as for sync. */
    private suspend fun isDataOf(session: AccountSession): Boolean {
        val owner = localData.getOverview().getOrNull()?.syncedUid ?: return false
        return session.knownUid == owner || session is AccountSession.SignInExpired && session.account == null
    }
}
