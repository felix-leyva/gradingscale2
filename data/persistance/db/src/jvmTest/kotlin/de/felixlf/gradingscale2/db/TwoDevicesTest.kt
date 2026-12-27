package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.sync.PushResult
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Two devices of one teacher on one server with its rules, each of which edits while it is offline. */
class TwoDevicesTest {
    private suspend fun PullTestDevice.sync() {
        assertTrue(pull().isRight())
        assertEquals(PushResult.Done, world.worker().push())
    }

    /** All entity tables, without the internal row numbers. */
    private suspend fun PullTestDevice.content(): Map<String, Set<Map<String, String?>>> {
        val tables = world.driver.dump()
        return SyncedTable.entries.associate { synced ->
            synced.table to tables.getValue(synced.table).map { it - "stored_rowid" }.toSet()
        }
    }

    private fun twoDevices(block: suspend (phone: PullTestDevice, laptop: PullTestDevice) -> Unit) = runBlocking {
        val server = FakeSyncServer()
        // Only its clock is used: the devices write through the rules.
        val account = ServerAccount(server).apply { setEpoch(null) }
        SyncWorld.open(server, deviceId = "phone").use { phone ->
            SyncWorld.open(server, deviceId = "laptop").use { laptop ->
                val devices = listOf(PullTestDevice(phone, account), PullTestDevice(laptop, account))
                devices.first().edit(*SyncRowSamples.all.toTypedArray())
                devices.forEach { it.sync() }
                assertEquals(devices.first().content(), devices.last().content())
                block(devices.first(), devices.last())
                devices.forEach { it.sync() }
                devices.forEach { it.sync() }
                assertEquals(devices.first().content(), devices.last().content())
                devices.forEach { device ->
                    assertEquals(emptyList(), device.world.inStore { changes.pending() })
                    assertEquals(emptyList(), device.world.inStore { parkedRows.all() })
                    assertEquals(0, device.world.daos.foreignKeyViolations())
                }
            }
        }
    }

    /** The example of §7.1: the later sync wins, and both show the same. */
    @Test
    fun the_same_grade_on_two_devices_ends_equal() = twoDevices { phone, laptop ->
        phone.edit(version(SyncRowSamples.criterionGrade, 3))
        laptop.edit(version(SyncRowSamples.criterionGrade, 2))
        laptop.sync()
        phone.sync()
        laptop.sync()
        val expected = PullTestDevice.row(SyncRowSamples.criterionGrade.key) to
            ContentHash.of(version(SyncRowSamples.criterionGrade, 3))
        listOf(phone, laptop).forEach { assertEquals(expected.second, it.snapshot()[expected.first]) }
    }

    @Test
    fun other_edits_and_deletions_on_both_ends_equal() = twoDevices { phone, laptop ->
        phone.edit(version(SyncRowSamples.rubric, 1), version(SyncRowSamples.student, 1), SyncItem.Student("new", "New", sortKey = 50))
        phone.edit(SyncItem.ClassMember("k2", "new", position = 4))
        phone.delete(key(SyncCollectionType.Grades, "g0a"))
        laptop.edit(version(SyncRowSamples.schoolClass, 1), version(SyncRowSamples.rosterRow, 1))
        laptop.delete(key(SyncCollectionType.Evaluations, "e2"), key(SyncCollectionType.Classes, "k0"))
    }

    /** Graded offline on the phone, deleted on the laptop: delete wins, and the phone keeps the notice. */
    @Test
    fun a_grade_for_a_student_who_was_deleted_elsewhere_is_discarded() = twoDevices { phone, laptop ->
        laptop.delete(key(SyncCollectionType.Students, ADA))
        laptop.sync()
        phone.edit(version(SyncRowSamples.criterionGrade, 1))
        phone.sync()
        val after = phone.snapshot()
        assertFalse(PullTestDevice.row(SyncRowSamples.student.key) in after)
        // The laptop sent a tombstone for the grade too, which goes before the one of the student and names the grade itself.
        val grade = SyncRowSamples.criterionGrade.key
        assertEquals(PullTestDevice.discardedBy(grade), after[PullTestDevice.entry(grade)])
    }

    // A rubric that both edited (§7.3)

    private suspend fun PullTestDevice.essay(): Rubric = world.inStore {
        assertIs<SyncItem.Rubric>(assertIs<LocalRow.Present>(localRows.read(SyncRowSamples.rubric.key)).item).rubric
    }

    private suspend fun PullTestDevice.editEssay(change: Rubric.() -> Rubric) =
        edit(SyncRowSamples.rubric.copy(rubric = essay().change()))

    private fun Rubric.withText(text: String) = copy(
        descriptors = persistentListOf(descriptors.first().copy(text = text), descriptors.last()),
    )

    /**
     * [edits] gets the devices in both orders and leaves some of its changes unsent. Then both sync until they are equal, and
     * after that nobody has anything to send: no merge may start an endless exchange.
     */
    private fun bothOrders(edits: suspend (first: PullTestDevice, second: PullTestDevice) -> Unit, expected: Rubric.() -> Rubric) =
        listOf(false, true).forEach { isSwapped ->
            twoDevices { phone, laptop ->
                val devices = if (isSwapped) listOf(laptop, phone) else listOf(phone, laptop)
                edits(devices.first(), devices.last())
                repeat(2) { devices.forEach { it.sync() } }
                val onServer = phone.world.server.read("users/${phone.world.uid}")

                devices.forEach { it.sync() }
                assertEquals(onServer, phone.world.server.read("users/${phone.world.uid}"), "nobody sent anything")
                devices.forEach { device ->
                    assertEquals(SyncRowSamples.rubric1.expected(), device.essay())
                    assertEquals(emptyList(), device.world.driver.rows("SELECT * FROM syncable"), "no entry of any status")
                }
            }
        }

    @Test
    fun two_devices_edit_other_parts_of_one_rubric() = bothOrders(
        edits = { first, second ->
            first.editEssay { copy(name = "First") }
            second.editEssay { copy(subject = null).withText("Second") }
        },
        expected = { copy(name = "First", subject = null).withText("Second") },
    )

    /** The later sync wins with its whole tree, so that the weights still sum to 1. */
    @Test
    fun two_devices_edit_the_criteria_on_both() {
        val content = SyncRowSamples.rubric1.criteria.first()
        val style = SyncRowSamples.rubric1.criteria.last()
        val thirds = persistentListOf(style.copy(weight = 1.0 / 3), Criterion("c3", "New", 1.0 / 3), content.copy(weight = 1.0 / 3))
        bothOrders(
            edits = { first, second ->
                first.editEssay { copy(isDraft = true, criteria = persistentListOf(content.copy(weight = 0.1), style.copy(weight = 0.9))) }
                second.editEssay { copy(criteria = thirds) }
            },
            expected = { copy(isDraft = true, criteria = thirds) },
        )
    }

    @Test
    fun two_devices_edit_one_rubric_in_three_rounds() = bothOrders(
        edits = { first, second ->
            (1..3).forEach { round ->
                first.editEssay { copy(name = "Round $round") }
                second.editEssay { withText("Round $round") }
                first.sync()
                second.sync()
            }
        },
        expected = { copy(name = "Round 3").withText("Round 3") },
    )

    /**
     * The laptop splits a criterion, the phone grades it offline. The grades are on the phone's list only, in no result and
     * not on the server. The other order, in which the grades are sent first, needs the rule for waiting rows (#113, PR 4).
     */
    @Test
    fun a_criterion_split_while_graded_sets_the_grades_aside() = listOf(false, true).forEach { isRubricEdited ->
        twoDevices { phone, laptop ->
            val halves = persistentListOf(Criterion("c2a", "Words", 0.5), Criterion("c2b", "Grammar", 0.5))
            val edited = SyncItem.CriterionGrade("e1", ADA, "c2", "l1")
            val added = SyncItem.CriterionGrade("e1", "ben", "c2", "l1", exactPercent = 0.8)
            laptop.editEssay {
                copy(
                    criteria = persistentListOf(criteria.first(), criteria.last().copy(subCriteria = halves)),
                    descriptors = persistentListOf(descriptors.first()),
                )
            }
            laptop.sync()
            phone.edit(edited, added)
            if (isRubricEdited) phone.editEssay { copy(name = "Phone") }
            phone.sync()
            laptop.sync()

            val listed = phone.world.inStore { setAsideGrades.all() }
            assertEquals(listOf(added, edited), listed.map { it.grade })
            assertEquals(listOf<String?>("Style", "Style"), listed.map { it.criterionName })
            assertEquals(emptyList(), laptop.world.inStore { setAsideGrades.all() }, "it knew only the grade that it deleted")
            val onServer = checkNotNull(phone.world.server.read("users/${phone.world.uid}/rows")).toString()
            assertFalse(ServerAccount.encoded(added.key) in onServer)
            if (isRubricEdited) assertEquals("Phone", laptop.essay().name)
        }
    }
}
