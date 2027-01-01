package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.StoppableTransport
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.SyncedTable
import de.felixlf.gradingscale2.db.convergence.Choices
import de.felixlf.gradingscale2.db.convergence.DeviceGroup
import de.felixlf.gradingscale2.db.convergence.EqualityCheck
import de.felixlf.gradingscale2.db.convergence.FakeConvergenceServer
import de.felixlf.gradingscale2.db.convergence.Settling
import de.felixlf.gradingscale2.db.convergence.StoredTables
import de.felixlf.gradingscale2.db.convergence.TeacherLedger
import de.felixlf.gradingscale2.db.convergence.WaitingCheck
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.sync.RoundResult
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The account was put back to a backup and has a higher epoch (#117): restored data plus what a device had not sent. */
class RestoredAccountTest {
    private val essay = SyncRowSamples.rubric
    private val exam = SyncRowSamples.evaluation
    private val scale = SyncRowSamples.scale
    private val facts = SyncRowSamples.criterionGrade
    private val style = key(SyncCollectionType.CriterionGrades, "e1", ADA, "c2")
    private val gradeOfBen = key(SyncCollectionType.CriterionGrades, "e1", "ben", "c1a")

    private val withoutStyle = essay.copy(
        rubric = essay.rubric.copy(criteria = persistentListOf(Criterion("c1", "Content", 1.0, essay.rubric.criteria.first().subCriteria))),
    )

    private fun rubric(name: String = "Essay", subject: String? = "Spanish") =
        essay.copy(rubric = essay.rubric.copy(name = name, subject = subject))

    private suspend fun PullTestDevice.assertStored(vararg items: SyncItem) {
        val rows = snapshot()
        items.forEach { assertEquals(ContentHash.of(it), rows[row(it.key)], "${it.key}") }
    }

    @Test
    fun what_was_sent_is_undone_and_what_was_not_stays() = syncedTest {
        edit(version(exam, 1), rubric(name = "Unsent name"))
        delete(style)
        restore(changed = listOf(version(scale, 9), rubric(subject = "Restored"), version(facts, 9)), deleted = listOf(gradeOfBen))

        assertRound()

        assertStored(version(scale, 9), version(facts, 9), version(exam, 1), rubric("Unsent name", "Restored"))
        assertFalse(row(gradeOfBen) in snapshot(), "newer than the backup")
        assertFalse(isAliveOnServer(style), "the deletion was not lost")
        assertEquals(2L to null, epochAndResync())
        world.assertInSync()
    }

    @Test
    fun nothing_is_sent_or_told_for_a_device_without_changes() = syncedTest {
        restore(changed = listOf(version(exam, 9)), deleted = listOf(facts.key, gradeOfBen))
        val before = account.server.read("users/${world.uid}/rows")

        assertRound()

        assertEquals(before, account.server.read("users/${world.uid}/rows"))
        assertEquals(emptyList(), notices())
        world.assertInSync()
        assertEquals(emptyMap(), changesOf { assertRound() })
    }

    /** On three devices: `d1` has nothing unsent, `d2` works offline, `d3` has a batch on its way. */
    @Test
    fun three_devices_end_with_the_restored_data_and_the_unsent_changes() = listOf(false, true).forEach { isLanded ->
        threeDevicesTest { group ->
            val (d1, d2, d3) = group.worlds
            val restore = AccountRestore(FakeAccountAdmin(checkNotNull(group.server.fake)), d1.uid)
            val backup = restore.backup()
            d1.saveStudent("ana", "Sent after the backup")
            d2.daos.classDao.addMembers("k1", listOf("eve"), emptyList()).assertWritten()
            d3.daos.evaluationDao.deleteEvaluation("e2").assertWritten()
            repeat(2) { group.devices.forEach { assertEquals(RoundResult.Done, it.round()) } }

            d2.grade("e1", "ben", "c2", "l2")
            d2.daos.classDao.addMembers("k0", listOf("gil"), listOf(Student("gil", "Gil"))).assertWritten()
            d2.daos.gradeDao.deleteCriterionGrade("e1", "ana", "c1a").assertWritten()
            val rubric = d2.daos.rubricDao.getRubrics().first().first { it.id == "r1" }
            d2.daos.rubricDao.upsertRubric(rubric.copy(name = "Unsent")).assertWritten()
            d3.saveStudent("dana", "On its way")
            val line = StoppableTransport(d3.transport)
            line.beforeNext(PUSH) { if (isLanded) d3.network.loseNextAnswer() else d3.network.dropNextRequest() }
            assertEquals(RoundResult.TryLater, d3.roundWith(line))
            restore.run(backup)

            assertEquals(emptyList(), Settling(group.devices, group.server).settle())

            val tables = group.worlds.associate { it.deviceId to StoredTables.of(it) }
            assertEquals(emptyList(), EqualityCheck.differences(tables))
            group.worlds.forEach {
                assertEquals(emptyList(), EqualityCheck.differencesToServer(it, it.transport) + WaitingCheck.problems(it), it.deviceId)
            }
            val end = tables.getValue("d1")
            val names = end.of(SyncedTable.STUDENT).map { it["name"] }.toSet()
            assertEquals(setOf("Ana", "Ben", "Cem", if (isLanded) "Dana" else "On its way", "Eve", "Fred", "Gil"), names)
            assertTrue(key(SyncCollectionType.Evaluations, "e2") in end.keys)
            assertFalse(key(SyncCollectionType.ClassMembers, "k1", "eve") in end.keys)
            assertTrue(key(SyncCollectionType.CriterionGrades, "e1", "ben", "c2") in end.keys)
            assertFalse(key(SyncCollectionType.CriterionGrades, "e1", "ana", "c1a") in end.keys)
            assertEquals("Unsent", end.of(SyncedTable.RUBRIC).single { it["id"] == "r1" }["name"])
        }
    }

    private suspend fun SyncWorld.grade(evaluation: String, pupil: String, criterion: String, level: String) =
        daos.gradeDao.upsertCriterionGrade(CriterionGrade(evaluation, pupil, criterion, level)).assertWritten()

    private fun threeDevicesTest(block: suspend (DeviceGroup) -> Unit) = runBlocking {
        DeviceGroup.open(FakeConvergenceServer(), uid = "uid-1", size = 3).use { group ->
            group.start(TeacherLedger(), Choices(Random(seed = 0)))
            block(group)
        }
    }

    /** Delete wins also here, and the teacher is told. */
    @Test
    fun an_unsent_grade_goes_with_a_pupil_who_is_newer_than_the_backup() = syncedTest {
        edit(version(facts, 1))
        restore(deleted = withChildren(SyncRowSamples.student.key).toList())

        assertRound()

        assertFalse(row(facts.key) in snapshot())
        assertEquals(1, notices().size)
        assertTrue(notices().single().startsWith("deleted students~"), "${notices()}")
        assertTrue(notices().single().endsWith("1 grades, 0 other"), "${notices()}")
    }

    @Test
    fun a_class_newer_than_the_backup_comes_back_for_a_new_evaluation() = syncedTest {
        val club = key(SyncCollectionType.Classes, "k0")
        world.daos.evaluationDao.upsertEvaluation(Evaluation("e9", "r1", "New", "k0")).assertWritten()
        restore(deleted = withChildren(club).toList())

        assertRound()

        listOf(club, key(SyncCollectionType.ClassMembers, "k0", "ben"), key(SyncCollectionType.RosterRows, "e9", "ben"))
            .forEach { assertTrue(isAliveOnServer(it), "$it") }
        assertTrue(notices().single().startsWith("back classes~k0"), "${notices()}")
        world.assertInSync()
    }

    /** The rubric loses a criterion with a grade that the teacher has just given: it is set aside as in any pull. */
    @Test
    fun an_unsent_grade_on_a_criterion_newer_than_the_backup_is_set_aside() = syncedTest {
        val graded = SyncItem.CriterionGrade("e1", ADA, "c2", "l1", exactPercent = 0.95)
        edit(graded)
        restore(changed = listOf(withoutStyle), deleted = listOf(style))

        assertRound()

        assertEquals(listOf("aside rubrics~r1: [0.95]"), notices())
        assertEquals(LocalRow.Gone, world.inStore { localRows.read(style) })
        world.assertInSync()
    }

    /** Another device gave the evaluation another rubric after the backup, and it was graded there. */
    @Test
    fun a_grade_on_a_rubric_that_the_restore_takes_from_the_evaluation_is_set_aside() = syncedTest {
        val voice = SyncItem.CriterionGrade("e1", ADA, "d1", "g1a", exactPercent = 0.95)
        val oldGrades = listOf(facts.key, style, gradeOfBen)
        account.batch {
            put(exam.copy(rubricId = "r2"), rev = 4)
            oldGrades.forEach { delete(it, rev = 4) }
            put(voice.copy(exactPercent = 0.9), rev = 1)
        }
        assertRound()
        edit(voice)
        restore(deleted = listOf(voice.key))

        assertRound()

        assertStored(exam, facts)
        assertEquals(listOf("aside rubrics~r2: [0.95]"), notices())
        assertEquals(LocalRow.Gone, world.inStore { localRows.read(voice.key) })
        assertFalse(isAliveOnServer(voice.key))
        world.assertInSync()
    }

    @Test
    fun a_grade_set_aside_before_stays_on_the_list() = syncedTest {
        val lost = SyncItem.CriterionGrade("e1", ADA, "c2", "l2")
        account.put(withoutStyle, rev = 4)
        assertRound()
        assertEquals(listOf<RowKey>(lost.key), world.inStore { setAsideGrades.all() }.map { it.grade.key })

        restore(changed = listOf(withoutStyle), deleted = listOf(style))
        assertRound()

        assertEquals(listOf<RowKey>(lost.key), world.inStore { setAsideGrades.all() }.map { it.grade.key })
        world.assertInSync()
    }
}
