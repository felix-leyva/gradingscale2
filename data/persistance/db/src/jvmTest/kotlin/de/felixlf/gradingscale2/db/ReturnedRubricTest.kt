package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.sync.PushResult
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A rubric without evaluations is deleted on the laptop while the phone uses it (#407). Through the rules of the server, with a
 * third device that sees both or neither.
 */
class ReturnedRubricTest {
    private val rubric = SyncRowSamples.unusedRubric
    private val exam = SyncItem.Evaluation("e9", "r9", "New", "k1", sortKey = 40)
    private val rosterRow = SyncItem.RosterRow("e9", ADA, position = 1, leftClass = false)
    private val grade = SyncItem.CriterionGrade("e9", ADA, "n1", "l1", exactPercent = 0.8)
    private val examRows = listOf(
        exam,
        SyncItem.RosterRow("e9", "ben", position = 0, leftClass = false),
        rosterRow,
        grade,
    )

    /** What the phone adds after the tablet has gone offline. */
    private val newer = rubric.with { copy(criteria = persistentListOf(Criterion("n1", "New", 0.5), Criterion("n2", "Newer", 0.5))) }
    private val gradeOnNewer = SyncItem.CriterionGrade("e9", ADA, "n2", "l2")

    private fun SyncItem.Rubric.with(change: Rubric.() -> Rubric) = copy(rubric = rubric.change())

    private suspend fun PullTestDevice.push() = assertEquals(PushResult.Done, world.worker().push())

    private suspend fun PullTestDevice.sync() {
        assertTrue(pull().isRight())
        push()
    }

    private suspend fun PullTestDevice.deleteRubric() = assertTrue(world.daos.rubricDao.deleteRubric("r9").isRight())

    private suspend fun PullTestDevice.assertStored(vararg items: SyncItem) {
        val rows = snapshot()
        items.forEach { assertEquals(ContentHash.of(it), rows[row(it.key)], "${world.deviceId}: ${it.key}") }
    }

    private class Devices(val phone: PullTestDevice, val laptop: PullTestDevice, val tablet: PullTestDevice, val server: FakeSyncServer)

    /** All three have the rubric. */
    private fun devicesTest(block: suspend Devices.() -> Unit) = runBlocking {
        val server = FakeSyncServer()
        // Only its clock is used: the devices write through the rules.
        val account = ServerAccount(server).apply { setEpoch(null) }
        SyncWorld.open(server, deviceId = "phone").use { phone ->
            SyncWorld.open(server, deviceId = "laptop").use { laptop ->
                SyncWorld.open(server, deviceId = "tablet").use { tablet ->
                    val devices = listOf(phone, laptop, tablet).map { PullTestDevice(it, account) }
                    devices.first().edit(*(SyncRowSamples.all + rubric).toTypedArray())
                    devices.forEach { it.sync() }
                    Devices(devices[0], devices[1], devices[2], server).block()
                }
            }
        }
    }

    /** The phone sends an evaluation between the pull and the push of the laptop, whose tombstone the rules cannot refuse. */
    private suspend fun Devices.race(vararg made: SyncItem) {
        phone.edit(*made)
        laptop.deleteRubric()
        assertTrue(laptop.pull().isRight())
        phone.sync()
        // The laptop has not seen the evaluation, or it would bring the rubric back at once
        laptop.push()
        assertTrue("deletedAt" in phone.account.row(rubric.key) && "deletedAt" !in phone.account.row(exam.key))
    }

    /** Same content everywhere, nothing lost, set aside or waiting, and a further round writes nothing. */
    private suspend fun Devices.assertEndsWith(devices: List<PullTestDevice>, vararg items: SyncItem, case: String = "") {
        repeat(3) { devices.forEach { it.sync() } }
        val rows = server.read("users/uid-1/rows")
        devices.forEach { it.sync() }
        assertEquals(rows, server.read("users/uid-1/rows"), "$case: at rest")
        devices.forEach { device ->
            device.assertStored(*items)
            val name = "$case ${device.world.deviceId}"
            assertEquals(emptyList(), device.world.inStore { changes.pending() }, name)
            assertEquals(emptyList(), device.world.inStore { parkedRows.all() }, name)
            assertEquals(emptyList(), device.world.inStore { setAsideGrades.all() }, name)
            assertTrue(device.snapshot().values.none { it.startsWith("DISCARDED") }, name)
            assertEquals(0, device.world.daos.foreignKeyViolations(), name)
        }
        items.forEach { assertFalse("deletedAt" in phone.account.row(it.key), "$case ${it.key}") }
    }

    /** By device: where it says that the rubric had been deleted, and the device it names. Devices without a notice are left out. */
    private suspend fun told(devices: List<PullTestDevice>): Map<String, List<String>> = devices.associate { device ->
        val texts = device.notices()
        assertTrue(texts.all { it.startsWith("back rubrics~r9 (") }, "$texts")
        device.world.deviceId to texts.zip(device.storedNotices().reversed()) { text, stored ->
            "${text.substringAfter(", ").replace("), deleted:", ":")} by ${stored.substringAfter(" ")}"
        }
    }.filterValues { it.isNotEmpty() }

    /** Whoever comes first. In the last two orders the phone is lost for ever. */
    @Test
    fun an_evaluation_under_a_dead_rubric_is_saved_by_any_device() {
        val orders: List<Devices.() -> List<PullTestDevice>> = listOf(
            { listOf(phone, laptop, tablet) },
            { listOf(laptop, phone, tablet) },
            { listOf(tablet, laptop, phone) },
            { listOf(laptop, tablet) },
            { listOf(tablet, laptop) },
        )
        val told = listOf(
            mapOf("phone" to "New: ELSEWHERE by laptop", "laptop" to "New: UNKNOWN by phone"),
            mapOf("laptop" to "New: UNKNOWN by phone"),
            mapOf("tablet" to "New: ELSEWHERE by laptop", "laptop" to "New: UNKNOWN by tablet"),
            mapOf("laptop" to "New: UNKNOWN by phone"),
            mapOf("tablet" to "New: ELSEWHERE by laptop", "laptop" to "New: UNKNOWN by tablet"),
        )
        orders.forEachIndexed { index, order ->
            devicesTest {
                race(*examRows.toTypedArray())
                assertEndsWith(order(), rubric, *examRows.toTypedArray(), case = "order $index")
                assertEquals(told[index].mapValues { listOf(it.value) }, told(order()), "order $index")
            }
        }
    }

    /** The tombstone carries the server's last version, so an older copy never comes back, and the grade on `n2` finds its place. */
    @Test
    fun a_device_with_an_older_copy_brings_back_the_last_version() {
        val renamed = "Talk show"
        val ownExam = exam.copy(id = "e8", name = "Tablet", sortKey = 41)
        val offlineWork = mapOf<String, suspend PullTestDevice.() -> Unit>(
            "nothing" to {},
            "the rubric deleted too, and its body is the older one" to { deleteRubric() },
            "an edit" to { edit(rubric.with { copy(name = renamed) }) },
            "an evaluation" to { edit(ownExam) },
        )
        offlineWork.forEach { (name, work) ->
            listOf(true, false).forEach { isTabletFirst ->
                devicesTest {
                    phone.edit(newer)
                    phone.sync()
                    laptop.sync()
                    tablet.work()
                    race(*examRows.toTypedArray(), gradeOnNewer)

                    val order = if (isTabletFirst) listOf(tablet, laptop, phone) else listOf(laptop, tablet, phone)
                    val expected = if (name == "an edit") newer.with { copy(name = renamed) } else newer
                    val more = if (name == "an evaluation") listOf(ownExam) else emptyList()
                    assertEndsWith(
                        order,
                        expected,
                        *(examRows + gradeOnNewer + more).toTypedArray(),
                        case = "$name, tablet first $isTabletFirst",
                    )
                }
            }
        }
    }

    @Test
    fun a_device_that_downloads_for_the_first_time_brings_the_rubric_back() = devicesTest {
        race(*examRows.toTypedArray())
        SyncWorld.open(server, deviceId = "new").use { world ->
            val new = PullTestDevice(world, phone.account)
            assertTrue(new.pull().isRight())
            new.assertStored(rubric, *examRows.toTypedArray())
            assertEndsWith(listOf(new, laptop, phone), rubric, *examRows.toTypedArray())
            assertEquals(
                mapOf("new" to listOf("New: UNKNOWN by phone"), "laptop" to listOf("New: UNKNOWN by new")),
                told(listOf(new, laptop, phone)),
            )
        }
    }

    // Where the tombstone lands. Written past the rules, which take no evaluation under a rubric that is dead already.

    /** One device with the rubric, or one that deleted it before. */
    private fun landingTest(block: suspend PullTestDevice.() -> Unit) = listOf(true, false).forEach { isStored ->
        syncedTest {
            account.put(newer, rev = 3)
            assertPull()
            if (!isStored) {
                deleteRubric()
                push()
            }
            leaveOverlap()
            block()
        }
    }

    private suspend fun PullTestDevice.assertBackInOnePull() {
        assertStored(newest, *examRows.toTypedArray())
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
        assertEquals(listOf(rubric.key), world.inStore { changes.pending() })
        assertEquals(dead(5, newest), snapshot()[known(rubric.key)])
        push()
        assertTrue((examRows + rubric).none { "deletedAt" in account.row(it.key) })
    }

    /** The version that the tombstone carries. This device has never pulled it. */
    private val newest = newer.with { copy(name = "Newest") }

    @Test
    fun the_tombstone_can_come_on_an_earlier_page() = landingTest {
        val isStored = row(rubric.key) in snapshot()
        account.delete(rubric.key, rev = 5, kept = newest)
        account.put(SyncItem.Student("x0", "Filler", sortKey = 30), rev = 1)
        account.put(examRows, rev = 1)
        val afterFirstPage = pullInPages()
        assertFalse(row(exam.key) in afterFirstPage)
        if (isStored) {
            assertEquals(waits(ParkReason.IN_USE, 5), afterFirstPage[parked(rubric.key)])
        } else {
            assertEquals(dead(5, newest), afterFirstPage[known(rubric.key)])
        }
        assertBackInOnePull()
    }

    @Test
    fun the_tombstone_can_come_in_an_earlier_pull() = landingTest {
        account.delete(rubric.key, rev = 5, kept = newest)
        assertPull()
        assertFalse(row(rubric.key) in snapshot())
        assertEquals(dead(5, newest), snapshot()[known(rubric.key)])
        leaveOverlap()
        account.put(examRows, rev = 1)
        assertPull()
        assertBackInOnePull()
    }

    @Test
    fun the_tombstone_can_come_on_the_same_page() = landingTest {
        account.batch {
            delete(rubric.key, rev = 5, kept = newest)
            examRows.forEach { put(it, rev = 1) }
        }
        val transport = PullTransport(world.transport)
        assertTrue(pull(transport = transport).isRight())
        assertEquals(1, transport.pulls.size)
        assertBackInOnePull()
    }

    /** Nobody but the phone knows what was in the rubric: its tombstone was sent without content. */
    @Test
    fun a_first_download_while_the_evaluation_waits_deletes_nothing() = devicesTest {
        race(*examRows.toTypedArray())
        server.write("users/uid-1/rows/${ServerAccount.encoded(rubric.key)}", JsonObject(phone.account.row(rubric.key) - "v"))
        SyncWorld.open(server, deviceId = "new").use { world ->
            val new = PullTestDevice(world, phone.account)
            repeat(2) { new.sync() }
            examRows.forEach { assertEquals(waits(ParkReason.MISSING_PARENT, 1), new.snapshot()[parked(it.key)], "${it.key}") }
            assertEquals(emptyList(), world.inStore { changes.pending() })
            examRows.forEach { assertFalse("deletedAt" in phone.account.row(it.key), "${it.key}") }
            assertEndsWith(listOf(phone, new, laptop), rubric, *examRows.toTypedArray())
        }
    }

    @Test
    fun two_devices_that_deleted_it_get_it_back() = devicesTest {
        tablet.deleteRubric()
        race(*examRows.toTypedArray())
        assertEndsWith(listOf(tablet, laptop, phone), rubric, *examRows.toTypedArray())
        // The tablet had not sent its deletion, the laptop had
        assertEquals(
            mapOf("tablet" to listOf("New: UNKNOWN by phone"), "laptop" to listOf("New: UNKNOWN by tablet")),
            told(listOf(tablet, laptop, phone)),
        )
    }

    /** The groups come back one after the other, and the notice names the device of the evaluation that the list names. */
    @Test
    fun of_two_evaluations_the_first_of_the_list_is_named_with_its_own_device() = devicesTest {
        // The higher id, so that the order of the list is not that of the waiting rows
        val first = SyncItem.Evaluation("f1", "r9", "First", "k0", sortKey = 39)
        val otherClass = SyncRowSamples.all.first { it is SyncItem.SchoolClass } as SyncItem.SchoolClass
        phone.edit(otherClass.copy(id = "k7"))
        listOf(phone, laptop, tablet).forEach { it.sync() }
        phone.edit(exam.copy(classId = "k7"))
        tablet.edit(first)
        phone.sync()
        tablet.sync()
        laptop.deleteRubric()
        laptop.delete(key(SyncCollectionType.Classes, "k7"))
        assertTrue(laptop.pull().isRight())

        val back = laptop.world.notices.observe().first().filterIsInstance<SyncNotice.RubricIsBack>().single()
        assertEquals(listOf<Any?>("First", DeletedWhere.HERE), listOf(back.evaluationName, back.deleted))
        assertEquals(listOf("1 phone", "2 tablet"), laptop.storedNotices(), "the class, then the rubric")
    }

    /** With and without the rubric on the server: before a restore it had been deleted, so nobody uses it again. */
    @Test
    fun a_restored_account_makes_no_notice() = listOf(true, false).forEach { isRubricSent ->
        mapOf(0L to emptyList(), 2L to listOf("back rubrics~r9 (Debate, New), deleted: UNKNOWN")).forEach { (rev, expected) ->
            syncedTest {
                world.inStore { knownRows.put(KnownRow(rubric.key, rev, isDeleted = true, hash = null, base = SyncBase.of(rubric))) }
                if (isRubricSent) account.put(rubric, rev = 3)
                account.put(exam, rev = 1)
                assertPull()
                assertStored(rubric, exam)
                assertEquals(expected, notices(), "sent $isRubricSent, rev $rev")
            }
        }
    }

    /** Between two batches of the sender. An evaluation that is made later is not the reason, so nothing is told. */
    @Test
    fun a_rubric_that_comes_back_without_an_evaluation_is_not_told() = syncedTest {
        world.inStore { knownRows.put(KnownRow(rubric.key, 2, isDeleted = true, hash = null, base = SyncBase.of(rubric))) }
        account.put(rubric, rev = 3)
        assertPull()
        assertEquals(emptyList(), storedNotices())
        account.put(exam, rev = 1)
        assertPull()
        assertStored(rubric, exam)
        assertEquals(emptyList(), notices())
    }

    /** Each deletion replaces the content of the one before. */
    @Test
    fun after_a_second_deletion_the_newest_version_counts() = devicesTest {
        race(*examRows.toTypedArray())
        repeat(2) { listOf(phone, laptop).forEach { it.sync() } }
        phone.delete(exam.key)
        phone.sync()
        phone.edit(newer)
        phone.sync()
        laptop.sync()
        laptop.deleteRubric()
        assertTrue(laptop.pull().isRight())
        phone.edit(*examRows.toTypedArray(), gradeOnNewer)
        phone.sync()
        laptop.push()
        assertEndsWith(listOf(tablet, laptop, phone), newer, *examRows.toTypedArray(), gradeOnNewer)
    }

    @Test
    fun class_and_rubric_deleted_together_both_come_back() = listOf(false, true).forEach { isTabletFirst ->
        listOf(false, true).forEach { isArchived ->
            devicesTest {
                val club = SyncItem.SchoolClass("k0", "Club", isArchived, sortKey = 1)
                phone.edit(club)
                listOf(phone, laptop, tablet).forEach { it.sync() }
                val inClub = listOf(
                    exam.copy(classId = "k0"),
                    SyncItem.RosterRow("e9", "ben", position = 0, leftClass = false),
                    grade.copy(studentId = "ben"),
                )
                laptop.delete(club.key)
                race(*inClub.toTypedArray())
                val order = if (isTabletFirst) listOf(tablet, laptop, phone) else listOf(laptop, tablet, phone)
                val member = SyncItem.ClassMember("k0", "ben", position = 0)
                val case = "tablet first $isTabletFirst, archived $isArchived"
                assertEndsWith(order, rubric, club, member, *inClub.toTypedArray(), case = case)
            }
        }
    }

    private suspend fun Devices.assertRubricGoneAfterRounds(devices: List<PullTestDevice>) {
        repeat(3) { devices.forEach { it.sync() } }
        devices.forEach { assertFalse(row(rubric.key) in it.snapshot(), it.world.deviceId) }
        assertTrue("deletedAt" in phone.account.row(rubric.key))
    }

    /** The tablet still has the evaluation with the old rubric when the move and the deletion arrive together. */
    @Test
    fun an_evaluation_that_moved_away_keeps_its_old_rubric_no_longer() = devicesTest {
        val ungraded = examRows - grade
        phone.edit(*ungraded.toTypedArray())
        listOf(phone, laptop, tablet).forEach { it.sync() }
        val moved = exam.copy(rubricId = "r1")
        phone.edit(moved)
        phone.sync()
        laptop.sync()
        laptop.deleteRubric()
        laptop.push()
        assertRubricGoneAfterRounds(listOf(tablet, phone, laptop))
        listOf(tablet, phone, laptop).forEach { it.assertStored(moved, *(ungraded - exam).toTypedArray()) }
        assertEquals(emptyList(), tablet.notices())
    }

    /** Whoever pulls first decides: nobody but the phone knows that its evaluation has moved away. */
    @Test
    fun an_unsent_move_away_from_it_is_kept() = listOf(true, false).forEach { isPhoneFirst ->
        devicesTest {
            val ungraded = examRows - grade
            race(*ungraded.toTypedArray())
            val moved = exam.copy(rubricId = "r1")
            phone.edit(moved)
            val expected = listOf(moved) + (ungraded - exam)
            if (isPhoneFirst) {
                assertRubricGoneAfterRounds(listOf(phone, laptop, tablet))
                listOf(phone, laptop, tablet).forEach { it.assertStored(*expected.toTypedArray()) }
            } else {
                assertEndsWith(listOf(laptop, tablet, phone), rubric, *expected.toTypedArray())
            }
        }
    }

    @Test
    fun an_unsent_move_to_it_brings_it_back() = devicesTest {
        val old = exam.copy(rubricId = "r1")
        val others = examRows - exam - grade
        phone.edit(old, *others.toTypedArray())
        listOf(phone, laptop, tablet).forEach { it.sync() }
        phone.edit(exam, grade)
        laptop.deleteRubric()
        laptop.sync()
        assertEndsWith(listOf(phone, laptop, tablet), rubric, *examRows.toTypedArray())
    }

    /** The evaluation cannot be read yet, so the tombstone waits. The unsent edit here is not lost meanwhile. */
    @Test
    fun a_tombstone_that_waited_over_two_pulls_still_brings_its_content() = syncedTest {
        account.put(rubric, rev = 3)
        assertPull()
        edit(rubric.with { copy(subject = "Latin") })
        account.batch {
            putRaw(ServerAccount.encoded(exam.key)) {
                val parents = mapOf("p1" to JsonPrimitive("rubrics~r9"), "p2" to JsonPrimitive("classes~k1"))
                JsonObject(ServerAccount.envelope(rev = 1, time = it) + parents + ("c" to JsonPrimitive("evaluations")))
            }
            delete(rubric.key, rev = 5, kept = newer)
        }
        repeat(2) {
            assertTrue(pull().isRight())
            leaveOverlap()
            assertEquals(waits(ParkReason.IN_USE, 5), snapshot()[parked(rubric.key)])
        }
        account.put(examRows + gradeOnNewer, rev = 2)
        assertPull()
        val merged = newer.with { copy(subject = "Latin") }
        assertStored(merged, *examRows.toTypedArray(), gradeOnNewer)
        assertEquals(dead(5, newer), snapshot()[known(rubric.key)])
        assertEquals(listOf(rubric.key), world.inStore { changes.pending() })
        assertEquals(emptyList(), world.inStore { parkedRows.all() + setAsideGrades.all() })
    }

    /** The device that deleted it did not write the content of the tombstone, so only the notice of the return names it. */
    @Test
    fun what_the_content_of_the_tombstone_changes_here_names_no_device() = syncedTest {
        account.put(newer, rev = 3)
        account.put(examRows + gradeOnNewer, rev = 1)
        assertPull()
        edit(newer.with { copy(name = "Here") })
        account.delete(rubric.key, rev = 5, kept = rubric.with { copy(name = "There") }, by = "laptop")
        assertPull()
        val expected = listOf(
            "aside rubrics~r9: [0.245]" to "restore",
            "combined rubrics~r9 (Here): took [Criteria], overruled [Name]" to "restore",
            "back rubrics~r9 (Here, New), deleted: ELSEWHERE" to "laptop",
        )
        assertEquals(expected, notices().reversed().zip(storedNotices().map { it.substringAfter(" ") }))
    }

    /** Both keep it and send it. The later one merges with what the first has sent, on the base of the tombstone's content. */
    @Test
    fun edits_of_two_devices_that_keep_it_are_merged() = devicesTest {
        phone.edit(*examRows.toTypedArray(), rubric.with { copy(name = "Phone") })
        val ownExam = exam.copy(id = "e8", name = "Tablet", sortKey = 41)
        tablet.edit(ownExam, rubric.with { copy(subject = "Latin") })
        laptop.deleteRubric()
        laptop.sync()
        val merged = rubric.with { copy(name = "Phone", subject = "Latin") }
        assertEndsWith(listOf(phone, tablet, laptop), merged, ownExam, *examRows.toTypedArray())
    }

    @Test
    fun a_criterion_that_was_added_and_graded_offline_survives_the_return() = devicesTest {
        race(*examRows.toTypedArray())
        phone.edit(newer, gradeOnNewer)
        listOf(laptop, tablet).forEach { it.sync() }
        assertEndsWith(listOf(phone, laptop, tablet), newer, *examRows.toTypedArray(), gradeOnNewer)
    }

    @Test
    fun without_an_evaluation_it_is_gone_everywhere_also_after_it_was_back() = devicesTest {
        race(*examRows.toTypedArray())
        repeat(2) { listOf(phone, laptop, tablet).forEach { it.sync() } }
        laptop.delete(exam.key)
        laptop.deleteRubric()
        repeat(2) { listOf(laptop, tablet, phone).forEach { it.sync() } }
        val gone = examRows.map { it.key } + rubric.key
        listOf(phone, laptop, tablet).forEach { device ->
            val rows = device.snapshot()
            gone.forEach { assertFalse(row(it) in rows, "${device.world.deviceId} $it") }
            assertEquals(emptyList(), device.world.inStore { changes.pending() })
        }
        gone.forEach { assertTrue("deletedAt" in phone.account.row(it), "$it") }
        assertEquals(emptyMap(), told(listOf(phone, laptop, tablet)))
        assertFalse("deletedAt" in phone.account.row(key(SyncCollectionType.Classes, "k1")))
    }
}
