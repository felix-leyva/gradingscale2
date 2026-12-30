package de.felixlf.gradingscale2.entities.features.rubric.editor

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RubricArrival
import de.felixlf.gradingscale2.entities.sync.RubricArrivals
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.AccountDeviceList
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class EditorSyncImplTest {
    private val confirmed = mutableListOf<Set<Long>>()

    private fun keyOf(collection: SyncCollectionType, id: String) = RowKey(collection, persistentListOf(id))

    private fun combined(id: Long, rubricId: String) = SyncNotice.RubricCombined(
        id = id,
        subject = keyOf(SyncCollectionType.Rubrics, rubricId),
        device = null,
        rubricName = "Oral exam",
        taken = persistentSetOf(RubricPart.Criteria),
        overruled = persistentSetOf(),
    )

    private fun sut(
        notices: Flow<ImmutableList<SyncNotice>> = flowOf(persistentListOf()),
        devices: Flow<AccountDeviceList> = flowOf(AccountDeviceList.Empty),
        vararg arrivals: RubricArrival,
    ) = EditorSyncImpl(
        arrivals = object : RubricArrivals {
            override fun observe() = flowOf(*arrivals)
        },
        notices = object : SyncNotices {
            override fun observe() = notices

            override suspend fun markSeen(ids: Set<Long>): Option<Unit> = Some(Unit).also { confirmed += ids }

            override suspend fun deleteSetAsideGrades(noticeId: Long, grades: Set<RowKey>): Option<Unit> = None

            override suspend fun tryAgain(key: RowKey): Option<Unit> = None
        },
        devices = object : AccountDevices {
            override fun observe() = devices
        },
    )

    @Test
    fun onlyTheChangesOfThisRubric() = runTest {
        val sut = sut(arrivals = arrayOf(RubricArrival("other", "pixel"), RubricArrival("r", "windows"), RubricArrival("r", "pixel")))

        assertEquals(listOf("windows", "pixel"), sut.changesOf("r").toList())
    }

    /** "OK" says nothing about the grades that were set aside with the same merge, so their entry stays new. */
    @Test
    fun onlyTheMergesOfThisRubric_notItsSetAsideGrades() = runTest {
        val setAside = SyncNotice.GradesSetAside(
            id = 2,
            subject = keyOf(SyncCollectionType.Rubrics, "r"),
            device = null,
            rubricName = "Oral exam",
            grades = persistentListOf(),
            isSeen = false,
        )
        val sut = sut(notices = flowOf(persistentListOf(combined(1, "other"), setAside, combined(3, "r"))))

        assertEquals<Set<Long>>(setOf(3), sut.combinedNotices("r"))
    }

    @Test
    fun aDeviceWithoutAName_andAnUnknownOne_haveNone() = runTest {
        fun device(id: String, name: String?) = AccountDevice(id, name, kind = null, lastSeen = 0)
        val others = persistentListOf(device("a", null), device("b", " "), device("c", "Windows"))
        val sut = sut(devices = flowOf(AccountDeviceList(own = device("own", "Pixel 8"), others = others)))

        assertEquals(listOf(null, null, "Windows", null), listOf("a", "b", "c", "d").map { sut.deviceName(it) })
    }

    @Test
    fun whatCannotBeRead_isLeftOut() = runTest {
        val sut = sut(notices = flow { error("damaged") }, devices = flow { error("damaged") })

        assertEquals<Set<Long>>(emptySet(), sut.combinedNotices("r"))
        assertEquals(null, sut.deviceName("a"))
    }

    @Test
    fun nothingToConfirm_writesNothing() = runTest {
        sut().confirmNotices(emptySet())
        sut().confirmNotices(setOf(3))

        assertEquals(listOf(setOf(3L)), confirmed)
    }
}
