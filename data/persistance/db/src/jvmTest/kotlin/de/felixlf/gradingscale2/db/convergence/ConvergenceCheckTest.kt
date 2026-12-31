package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.CaptureWorld
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.SyncedTable
import de.felixlf.gradingscale2.db.convergence.RubricEdits.editRubric
import de.felixlf.gradingscale2.db.convergence.ScaleActions.deleteScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.NoticeBody
import de.felixlf.gradingscale2.entities.sync.store.NoticeBodyJson
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The check of the random runs finds what it is there for: each test breaks one thing on devices that were equal. */
class ConvergenceCheckTest {
    /** New with each [settledTest]: a reason holds for good, so it would explain the next case too. */
    private var ledger = TeacherLedger()
    private val choices = Choices(Random(seed = 1))

    private class Settled(val group: DeviceGroup, val server: FakeConvergenceServer, val teacher: TeacherAtDevice) {
        val first: SyncWorld = group.worlds.first()
        val second: SyncWorld = group.worlds.last()
    }

    /** Two devices with [StartData], at rest. */
    private fun settledTest(block: suspend Settled.() -> Unit) = SeedSuite.limited {
        ledger = TeacherLedger()
        val server = FakeConvergenceServer()
        DeviceGroup.open(server, uid = "uid-1", size = 2).use { group ->
            group.start(ledger, choices)
            Settled(group, server, TeacherAtDevice(group.worlds.first(), ledger, choices)).block()
        }
    }

    private suspend fun Settled.problems(): List<ConvergenceProblem> =
        ConvergenceCheck(group.worlds, ledger, server::transport).problems()

    private suspend fun Settled.checks(): Set<Check> = problems().map { it.check }.toSet()

    /** Past the triggers, as a bug in them would leave it. */
    private suspend fun SyncWorld.secretly(statement: String) {
        driver.sql("UPDATE sync_state SET capture = 0")
        driver.sql(statement)
        driver.sql("UPDATE sync_state SET capture = 1")
    }

    private suspend fun Settled.onBoth(statement: String) = group.worlds.forEach { it.secretly(statement) }

    @Test
    fun equal_devices_have_no_problem() = settledTest {
        assertEquals(emptyList(), problems())
        assertEquals(emptyList(), group.ending(ledger, Tally()).problems())
    }

    @Test
    fun a_changed_row_of_any_table_is_found() = SyncedTable.entries.forEach { table ->
        val column = when (table) {
            SyncedTable.GRADE_SCALE -> "grade_scale_name"
            SyncedTable.GRADE -> "named_grade"
            SyncedTable.DESCRIPTOR -> "text"
            SyncedTable.CLASS_STUDENT, SyncedTable.EVALUATION_STUDENT -> "position"
            SyncedTable.CRITERION_GRADE -> "level_key"
            else -> "name"
        }
        settledTest {
            second.secretly("UPDATE ${table.table} SET $column = '77' WHERE rowid = (SELECT MAX(rowid) FROM ${table.table})")
            val found = problems()
            assertEquals(setOf(Check.SAME_TABLES, Check.SAME_AS_SERVER), found.map { it.check }.toSet(), "$table")
            assertEquals(1, found.count { it.check == Check.SAME_TABLES && it.detail.startsWith("$table:") }, "$found")
        }
    }

    @Test
    fun equal_devices_that_differ_from_the_server_are_found() = settledTest {
        onBoth("UPDATE student SET name = 'Eva' WHERE id = 'eve'")
        assertEquals(setOf(Check.SAME_AS_SERVER), checks())
    }

    @Test
    fun a_row_that_only_the_server_has_is_found() = settledTest {
        val row = server.fake.read("users/uid-1/rows/students~eve") as JsonObject
        server.fake.write("users/uid-1/rows/students~gil", JsonObject(row + ("rev" to JsonPrimitive(1))))
        assertEquals(setOf(Check.SAME_AS_SERVER), checks())
    }

    @Test
    fun a_parked_row_is_found_unless_it_is_a_grade_set_aside() = settledTest {
        first.driver.sql("INSERT INTO sync_parked VALUES ('lost:x', 0, '{}', 'LOST_CRITERION', '')")
        assertEquals(emptySet(), checks())
        first.driver.sql("INSERT INTO sync_parked VALUES ('students~x', 1, '{}', 'MISSING_PARENT', '7')")
        assertEquals(setOf(Check.NOTHING_PARKED), checks())
    }

    @Test
    fun an_entry_that_failed_or_waits_is_found() = listOf("FAILED", "PENDING", "SENDING").forEach { status ->
        settledTest {
            second.driver.sql("INSERT INTO syncable (collection, k1, status, created_at) VALUES ('students', 'eve', '$status', 1)")
            assertEquals(setOf(Check.NOTHING_WAITS), checks(), status)
        }
    }

    /** What the teacher is told about is no problem, but it has to end with "OK to all". */
    @Test
    fun a_discarded_entry_without_a_notice_is_found_after_ok() = settledTest {
        second.driver.sql(
            "INSERT INTO syncable (collection, k1, status, last_error, created_at) VALUES ('students', 'x', 'DISCARDED', 'students~x', 1)",
        )
        assertEquals(setOf(Check.NOTHING_WAITS), checks())
    }

    @Test
    fun an_open_batch_is_found() = settledTest {
        second.driver.sql("INSERT INTO sync_batch (id, seq, body) VALUES ('b', 9, '{}')")
        assertEquals(setOf(Check.NO_OPEN_BATCH), checks())
    }

    @Test
    fun a_wrong_sync_state_is_found() =
        listOf("capture = 0", "uid = 'other'", "device_id = 'other'", "epoch = 9").forEach { change ->
            settledTest {
                second.driver.sql("UPDATE sync_state SET $change")
                assertContains(checks(), Check.SYNC_STATE, change)
            }
        }

    @Test
    fun a_rubric_that_does_not_load_is_found() = settledTest {
        onBoth("UPDATE criterion SET weight = 0.9 WHERE id = 'c2'")
        assertContains(checks(), Check.RUBRICS_LOAD)
    }

    @Test
    fun a_roster_that_is_not_the_class_is_found() = listOf(
        "UPDATE evaluation_student SET left_class = 1 WHERE evaluation_id = 'e1' AND student_id = 'cem'",
        "DELETE FROM evaluation_student WHERE evaluation_id = 'e1' AND student_id = 'cem'",
        "INSERT INTO evaluation_student VALUES ('e1', 'eve', 9, 0)",
    ).forEach { damage ->
        settledTest {
            onBoth(damage)
            assertEquals(setOf(Check.ROSTER_IS_CLASS, Check.SAME_AS_SERVER), checks(), damage)
        }
    }

    /** `c1` has sub-criteria, and `d1b` belongs to another rubric. */
    @Test
    fun a_grade_on_no_leaf_of_its_rubric_is_found() = listOf("c1", "d1b").forEach { criterion ->
        settledTest {
            onBoth("INSERT INTO criterion_grade VALUES ('e1', 'cem', '$criterion', 'l1', NULL)")
            assertEquals(setOf(Check.GRADES_FIT_RUBRIC, Check.SAME_AS_SERVER), checks(), criterion)
        }
    }

    @Test
    fun a_grade_without_a_roster_row_is_found() = settledTest {
        onBoth("PRAGMA foreign_keys = OFF")
        onBoth("INSERT INTO criterion_grade VALUES ('e1', 'eve', 'c2', 'l1', NULL)")
        assertEquals(setOf(Check.GRADES_FIT_RUBRIC, Check.FOREIGN_KEYS, Check.SAME_AS_SERVER), checks())
    }

    @Test
    fun a_rubric_without_the_levels_of_its_deleted_scale_is_found() = settledTest {
        onBoth("DELETE FROM custom_level WHERE rubric_id = 'r1'")
        onBoth("UPDATE rubric SET level_mode_type = 'ONE_PER_GRADE' WHERE id = 'r1'")
        assertEquals(setOf(Check.SAME_AS_SERVER), checks(), "the scale is there")
        onBoth("DELETE FROM grade_scale WHERE id = 'scale-a'")
        assertContains(checks(), Check.LEVELS_KEPT)
    }

    @Test
    fun what_is_gone_without_a_reason_is_found() = listOf(
        "criterion_grade WHERE criterion_id = 'c2' AND student_id = 'ana'",
        "class_student WHERE class_id = 'k0' AND student_id = 'cem'",
        "evaluation WHERE id = 'e3'",
        "student WHERE id = 'eve'",
        "school_class WHERE id = 'k0'",
        "rubric WHERE id = 'r2'",
        "grade WHERE uuid = 'a2'",
        "grade_scale WHERE id = 'scale-b'",
    ).forEach { thing ->
        settledTest {
            onBoth("DELETE FROM $thing")
            assertContains(checks(), Check.NOTHING_LOST, thing)
        }
    }

    private fun cell(evaluation: String, pupil: String, criterion: String) =
        key(SyncCollectionType.CriterionGrades, evaluation, pupil, criterion)

    /** The merge that sync would tell about, on both devices. */
    private suspend fun Settled.overruleCriteria(rubricId: String) {
        val body = NoticeBodyJson.write(NoticeBody.RubricCombined("Essay", taken = emptySet(), overruled = setOf(RubricPart.Criteria)))
        val values = "'RUBRIC_COMBINED', 'rubrics~$rubricId', '$body', 1"
        onBoth("INSERT INTO sync_notice (kind, subject, body, created_at) VALUES ($values)")
        group.look(ledger)
    }

    private suspend fun TeacherAtDevice.changeWeights(main: Double) = editRubric("r1") { rubric ->
        rubric.copy(criteria = rubric.criteria.zip(listOf(main, 1 - main)) { it, weight -> it.copy(weight = weight) }.toPersistentList())
    }

    /** The list of grades set aside is no excuse for a wrong version of a rubric. */
    @Test
    fun a_grade_that_was_set_aside_without_a_reason_is_found() = settledTest {
        onBoth("DELETE FROM criterion_grade WHERE criterion_id = 'c2' AND student_id = 'ana'")
        ledger.setAside += cell("e1", "ana", "c2")
        assertEquals(setOf(Check.NOTHING_LOST, Check.SAME_AS_SERVER), checks())
        overruleCriteria("r2")
        overruleCriteria("r1")
        teacher.changeWeights(0.7)
        assertContains(checks(), Check.NOTHING_LOST, "one device alone has nothing to overrule")
        TeacherAtDevice(second, ledger, choices).changeWeights(0.2)
        assertFalse(Check.NOTHING_LOST in checks())
    }

    @Test
    fun a_grade_that_was_set_aside_with_its_criterion_or_rubric_is_no_loss() = listOf<suspend TeacherAtDevice.() -> Unit>(
        { editRubric("r1") { it.copy(criteria = it.criteria.map(::split).toPersistentList()) } },
        { save(LossReason.NONE) { daos.evaluationDao.upsertEvaluation(Evaluation("e1", "r2", "Essay", "k1")) } },
    ).forEach { change ->
        settledTest {
            onBoth("DELETE FROM criterion_grade WHERE criterion_id = 'c2' AND student_id = 'ana'")
            ledger.setAside += cell("e1", "ana", "c2")
            teacher.change()
            val lost = problems().filter { it.check == Check.NOTHING_LOST }.map { it.detail }
            assertFalse(lost.any { "e1~ana~c2" in it }, "$lost")
        }
    }

    private fun split(main: Criterion) =
        if (main.id == "c2") main.copy(subCriteria = persistentListOf(Criterion("c2a", "Words", 1.0))) else main

    /** The first device deletes `r2` with its evaluation, while the second one makes another. */
    private suspend fun Settled.bringRubricBack() {
        teacher.save { daos.evaluationDao.deleteEvaluation("e3") }
        teacher.save { daos.rubricDao.deleteRubric("r2").getOrNone() }
        TeacherAtDevice(second, ledger, choices).save { daos.evaluationDao.upsertEvaluation(Evaluation("e9", "r2", "New", "k1")) }
        Settling(group.devices, server).settle()
        group.look(ledger)
        assertEquals(emptyList(), problems())
    }

    @Test
    fun a_rubric_that_came_back_without_a_part_is_found() = listOf(
        "criterion WHERE id = 'd1b'",
        "custom_level WHERE rubric_id = 'r2'",
        "descriptor WHERE rubric_id = 'r2'",
    ).forEach { part ->
        settledTest {
            TeacherAtDevice(second, ledger, choices).editRubric("r2") {
                it.copy(descriptors = persistentListOf(Descriptor("r2", "d1b", "m1", "Text")))
            }
            Settling(group.devices, server).settle()
            bringRubricBack()
            onBoth("DELETE FROM $part")
            assertContains(checks(), Check.RETURNED_WHOLE, part)
        }
    }

    /** That a teacher changed the levels explains only a text on a level that the rubric has no longer. */
    @Test
    fun a_missing_text_on_a_level_that_the_rubric_still_has_is_found() = mapOf<String, suspend TeacherAtDevice.() -> Unit>(
        "own levels" to {
            editRubric("r2") {
                val levels = persistentListOf(CustomLevel("m1", "Renamed", 0.5), CustomLevel("m2", "Added", 0.0))
                it.copy(levelMode = LevelMode.Custom(levels))
            }
        },
        "a stored scale" to { editRubric("r2") { it.onScaleA() } },
        "the copy of a deleted scale" to {
            editRubric("r2") { it.onScaleA() }
            deleteScale("scale-a")
        },
    ).forEach { (levels, change) ->
        settledTest {
            teacher.change()
            Settling(group.devices, server).settle()
            group.look(ledger)
            bringRubricBack()
            assertFalse(Check.RETURNED_WHOLE in checks(), levels)
            onBoth("DELETE FROM descriptor WHERE rubric_id = 'r2'")
            assertContains(checks(), Check.RETURNED_WHOLE, levels)
        }
    }

    private fun Rubric.onScaleA() = copy(
        gradeScaleId = "scale-a",
        levelMode = LevelMode.OnePerGrade,
        descriptors = persistentListOf(Descriptor("r2", "d1a", "a1", "Clear")),
    )

    @Test
    fun a_rubric_that_came_back_without_what_a_teacher_removed_is_whole() = settledTest {
        bringRubricBack()
        teacher.editRubric("r2") { rubric ->
            rubric.copy(criteria = rubric.criteria.map { it.copy(subCriteria = persistentListOf()) }.toPersistentList())
        }
        Settling(group.devices, server).settle()
        assertEquals(emptySet(), checks())
    }

    @Test
    fun a_deleted_rubric_that_is_back_without_an_evaluation_is_found() = settledTest {
        teacher.save { daos.evaluationDao.deleteEvaluation("e3") }
        teacher.save { daos.rubricDao.deleteRubric("r2").getOrNone() }
        Settling(group.devices, server).settle()
        assertEquals(emptySet(), checks())
        assertTrue(first.daos.rubricDao.upsertRubric(CaptureWorld.rubric2).isSome())
        Settling(group.devices, server).settle()
        assertEquals(setOf(Check.DELETED_STAYS), checks())
        ledger.noteFalseOldCopy(first)
        assertEquals(emptySet(), checks())
    }

    private suspend fun Settled.deleteRubric2() = teacher.save { daos.rubricDao.deleteRubric("r2").getOrNone() }

    /** As a fault of the engine would do it, on all devices. */
    private suspend fun Settled.forceRubric2Back() {
        assertTrue(first.daos.rubricDao.upsertRubric(CaptureWorld.rubric2).isSome())
        Settling(group.devices, server).settle()
        group.look(ledger)
        assertTrue(group.worlds.all { "r2" in StoredTables.of(it).rubrics })
    }

    private suspend fun TeacherAtDevice.giveRubric(evaluation: String, rubric: String, classId: String) =
        save(LossReason.RUBRIC_CHANGED) { daos.evaluationDao.upsertEvaluation(Evaluation(evaluation, rubric, "Moved", classId)) }

    /** That an evaluation once had the rubric is no reason for ever. */
    @Test
    fun a_deleted_rubric_that_is_back_after_all_evaluations_left_it_is_found() = settledTest {
        TeacherAtDevice(second, ledger, choices).giveRubric("e3", "r1", "k1")
        Settling(group.devices, server).settle()
        group.look(ledger)
        deleteRubric2()
        Settling(group.devices, server).settle()
        group.look(ledger)
        assertEquals(emptySet(), checks())
        forceRubric2Back()
        assertEquals(setOf(Check.DELETED_STAYS), checks())
    }

    /** The deleting device knows the evaluation, but not that it has this rubric now. */
    @Test
    fun a_rubric_may_come_back_with_an_evaluation_that_another_device_moved_to_it() = settledTest {
        TeacherAtDevice(second, ledger, choices).giveRubric("e2", "r2", "k2")
        teacher.save { daos.evaluationDao.deleteEvaluation("e3") }
        deleteRubric2()
        Settling(group.devices, server).settle()
        assertTrue("r2" in StoredTables.of(first).rubrics)
        assertEquals(emptySet(), checks())
    }

    @Test
    fun a_deleted_rubric_that_is_back_is_not_explained_by_its_use_afterwards() = settledTest {
        teacher.save { daos.evaluationDao.deleteEvaluation("e3") }
        deleteRubric2()
        Settling(group.devices, server).settle()
        group.look(ledger)
        forceRubric2Back()
        group.worlds.map { TeacherAtDevice(it, ledger, choices) }.forEachIndexed { index, atDevice ->
            atDevice.save { daos.evaluationDao.upsertEvaluation(Evaluation("e9$index", "r2", "New", "k1")) }
            atDevice.giveRubric("e$index", "r2", "k$index")
        }
        Settling(group.devices, server).settle()
        assertEquals(setOf(Check.DELETED_STAYS), checks())
    }

    /** Its deletion wins over the edit, so the rubric has nothing to come back for. */
    @Test
    fun a_deleted_rubric_that_is_back_is_not_explained_by_an_edit_of_a_deleted_evaluation() = settledTest {
        teacher.save { daos.evaluationDao.deleteEvaluation("e3") }
        deleteRubric2()
        assertTrue(TeacherAtDevice(second, ledger, choices).save { daos.evaluationDao.renameEvaluation("e3", "Edited") })
        Settling(group.devices, server).settle()
        group.look(ledger)
        assertEquals(emptySet(), checks())
        forceRubric2Back()
        assertEquals(setOf(Check.DELETED_STAYS), checks())
    }

    /**
     * The server has the rubric deleted and its evaluation alive, although the first device deleted both. Only a refusal in
     * `syncable` explains that: without one the engine would have sent the tombstone of the rubric first.
     */
    @Test
    fun an_evaluation_whose_deletion_was_refused_explains_its_rubric_and_one_that_waits_does_not() = mapOf(
        "status = 'FAILED'" to true,
        "status = 'PENDING'" to true,
        "status = 'PENDING', last_error = 'REFUSED'" to true,
        "status = 'PENDING', last_error = NULL" to false,
        "status = 'PENDING', last_error = 'OTHER'" to false,
    ).forEach { (entry, isExplained) ->
        settledTest {
            teacher.save { daos.evaluationDao.deleteEvaluation("e3") }
            deleteRubric2()
            server.fake.refusesRow = { rowKey, _ -> rowKey == "evaluations~e3" }
            group.devices.first().round()
            server.fake.refusesRow = { _, _ -> false }
            first.driver.sql("UPDATE syncable SET $entry WHERE k1 = 'e3' AND last_error = 'REFUSED_DELETE'")
            group.look(ledger)
            group.devices.last().round()
            first.driver.sql("UPDATE syncable SET status = 'PENDING', last_error = NULL WHERE k1 = 'e3'")
            Settling(group.devices, server).settle()

            assertTrue(group.worlds.all { "r2" in StoredTables.of(it).rubrics && "e3" !in StoredTables.of(it).rubricOfEvaluation })
            assertEquals(if (isExplained) emptySet() else setOf(Check.DELETED_STAYS), checks(), entry)
        }
    }

    @Test
    fun a_refusal_explains_only_with_an_evaluation_that_was_deleted_on_the_same_device() = settledTest {
        val refused = mutableSetOf("e2")
        val deletions = RubricDeletions().also {
            it.evaluationsOutside = { _, _ -> emptySet() }
            it.refusedDeletions = { device, rubricId -> if (device == "d1" && rubricId == "r2") refused else setOf("e2", "e3") }
        }
        val before = StoredTables.of(first)
        teacher.save { daos.evaluationDao.deleteEvaluation("e3") }
        deleteRubric2()
        deletions.record("d1", before, StoredTables.of(first))
        listOf("d1", "d2").forEach { deletions.lookAtRefusals(it) }
        assertFalse(deletions.isReturnExplained("r2"))
        refused += "e3"
        deletions.lookAtRefusals("d1")
        assertTrue(deletions.isReturnExplained("r2"))
    }

    /** What a restore of the account took was deleted by nobody: an offline edit keeps it, and its rubric. */
    @Test
    fun an_edit_of_an_evaluation_explains_its_rubric_after_a_restore_but_not_after_a_deletion() =
        listOf(RubricDeletions.RESTORE to true, "d1" to false).forEach { (device, isExplained) ->
            settledTest {
                val deletions = RubricDeletions().also { it.evaluationsOutside = { _, _ -> setOf("e3") } }
                val before = StoredTables.of(first)
                teacher.save { daos.evaluationDao.deleteEvaluation("e3") }
                deleteRubric2()
                deletions.record(device, before, StoredTables.of(first))
                assertFalse(deletions.isReturnExplained("r2"), device)
                assertTrue(second.daos.evaluationDao.renameEvaluation("e3", "Edited").isSome())
                deletions.record("d2", before, StoredTables.of(second))
                assertEquals(isExplained, deletions.isReturnExplained("r2"), device)
            }
        }

    /** A grade that is entered again after it was cleared has no reason to go any more. */
    @Test
    fun a_reason_ends_when_the_same_device_enters_the_grade_again() = settledTest {
        teacher.save(LossReason.GRADE_CLEARED) { daos.gradeDao.deleteCriterionGrade("e1", "ana", "c2") }
        Settling(group.devices, server).settle()
        assertEquals(emptySet(), checks())
        teacher.save { daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ana", "c2", "l1", 0.99)) }
        Settling(group.devices, server).settle()
        onBoth("DELETE FROM criterion_grade WHERE criterion_id = 'c2' AND student_id = 'ana'")
        assertEquals(setOf(Check.NOTHING_LOST, Check.SAME_AS_SERVER), checks())
    }

    @Test
    fun an_old_grade_that_is_back_is_found() = settledTest {
        val old = first.driver.rows("SELECT exact_percent FROM criterion_grade WHERE criterion_id = 'c2' AND student_id = 'ana'")
            .single().getValue("exact_percent")
        teacher.save { daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ana", "c2", "l1", 0.99)) }
        Settling(group.devices, server).settle()
        assertEquals(emptySet(), checks())
        onBoth("UPDATE criterion_grade SET exact_percent = $old WHERE criterion_id = 'c2' AND student_id = 'ana'")
        assertEquals(setOf(Check.NO_OLD_GRADE, Check.SAME_AS_SERVER), checks())
    }

    /** All is equal, but nothing that is edited there would ever be sent. */
    @Test
    fun a_device_that_records_nothing_any_more_is_found() = settledTest {
        second.driver.sql("UPDATE sync_state SET capture = 0")
        val checks = group.ending(ledger, Tally()).problems().map { it.check }.toSet()
        assertEquals(setOf(Check.SYNC_STATE, Check.STILL_IN_SYNC), checks)
    }

    @Test
    fun a_device_whose_rounds_do_not_end_well_is_found() = settledTest {
        group.devices.last().line.isOffline = true
        val checks = group.ending(ledger, Tally()).problems().map { it.check }.toSet()
        assertEquals(setOf(Check.LAST_ROUND_DONE, Check.STILL_IN_SYNC), checks)
    }

    /** A whole random run, in which the second device never hears of one pupil. The check asks the server itself. */
    @Test
    fun a_transport_that_leaves_a_row_out_is_caught() {
        val checks = SeedSuite.limited {
            val server = FakeConvergenceServer()
            val lineOf = { world: SyncWorld ->
                val honest = server.transport(world)
                if (world.deviceId == "d2") LyingTransport(honest, hiddenRow = "students~eve") else honest
            }
            DeviceGroup.open(server, uid = "uid-1", size = 2, lineOf).use { group ->
                RoundsRun(group, ledger, Tally(), SEED_THAT_KEEPS_EVE).problems()
            }
        }.map { it.check }.toSet()
        assertEquals(setOf(Check.SAME_TABLES, Check.SAME_AS_SERVER), checks)
    }

    @Test
    fun a_failure_names_the_seed_and_how_to_repeat_it() = RunStyle.entries.forEach { style ->
        val problem = ConvergenceProblem(Check.REST, "still changing")
        val report = SeedReport(style, seed = 17, devices = 3, steps = listOf("d1: a step"), problems = listOf(problem)).toString()
        listOf("seed=17 devices=3", "REST: still changing", "d1: a step", "-Pconvergence.seeds=17").forEach { assertContains(report, it) }
    }

    private companion object {
        /** Nobody deletes the pupil or adds her to a class. */
        const val SEED_THAT_KEEPS_EVE = 0
    }
}
