package de.felixlf.gradingscale2.entities.sync

import de.felixlf.gradingscale2.entities.sync.store.Resync
import de.felixlf.gradingscale2.entities.sync.store.ResyncReason
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncStateTest {
    private fun state(epoch: Long?, resync: Resync? = null) = SyncState(
        uid = "uid-1",
        deviceId = "device-1",
        accountEmail = null,
        epoch = epoch,
        nextSeq = 1,
        cursor = 0,
        isCapturing = true,
        isFirstSyncDone = false,
        installationId = null,
        resync = resync,
    )

    private fun SyncState.epochsOfTheSameAccount() = listOf(null, 1L, 2L, 3L).filter { isOfEpoch(it) }

    @Test
    fun theAccountIsTheSameWhileItHasTheEpochOfTheLastDownload() {
        assertEquals(listOf<Long?>(2), state(epoch = 2).epochsOfTheSameAccount())
        assertEquals(false, state(epoch = 2).knowsNoEpoch)
    }

    @Test
    fun aDeviceThatNeverHadAnEpochOnlyFitsAnAccountWithoutOne() {
        assertEquals(listOf<Long?>(null), state(epoch = null).epochsOfTheSameAccount())
        assertEquals(true, state(epoch = null).knowsNoEpoch)
    }

    /** An emptied account must not look like a new one. */
    @Test
    fun aFullDownloadKeepsTheLastKnownEpoch() = ResyncReason.entries.forEach { reason ->
        val known = state(epoch = null, Resync(reason, epoch = 2))
        assertEquals(listOf<Long?>(2), known.epochsOfTheSameAccount(), reason.name)
        assertEquals(false, known.knowsNoEpoch, reason.name)

        val neverSynced = state(epoch = null, Resync(reason, epoch = null))
        assertEquals(listOf<Long?>(null), neverSynced.epochsOfTheSameAccount(), reason.name)
        assertEquals(true, neverSynced.knowsNoEpoch, reason.name)
    }

    @Test
    fun onlyAHigherEpochThanTheLastKnownOneIsARestore() {
        fun SyncState.higherEpochs() = listOf(null, 1L, 2L, 3L).filter { isBehind(it) }

        assertEquals(listOf<Long?>(3), state(epoch = 2).higherEpochs())
        assertEquals(emptyList(), state(epoch = null).higherEpochs(), "the first one it sees")
        ResyncReason.entries.forEach { reason ->
            assertEquals(listOf<Long?>(3), state(epoch = null, Resync(reason, epoch = 2)).higherEpochs(), reason.name)
            assertEquals(emptyList(), state(epoch = null, Resync(reason, epoch = null)).higherEpochs(), reason.name)
        }
    }

    /** Spelled out, because databases on devices hold these texts. */
    @Test
    fun storedReasonsDoNotChange() {
        assertEquals(listOf("OLD_COPY", "OTHER_EPOCH"), ResyncReason.entries.map { it.name })
    }
}
