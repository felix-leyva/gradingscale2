package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.PushSupport.puller
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.convergence.Choices
import de.felixlf.gradingscale2.db.convergence.ConvergenceProblem
import de.felixlf.gradingscale2.db.convergence.DeviceGroup
import de.felixlf.gradingscale2.db.convergence.EqualityCheck
import de.felixlf.gradingscale2.db.convergence.FakeConvergenceServer
import de.felixlf.gradingscale2.db.convergence.RubricEdits.editRubric
import de.felixlf.gradingscale2.db.convergence.Settling
import de.felixlf.gradingscale2.db.convergence.StoredTables
import de.felixlf.gradingscale2.db.convergence.TeacherAtDevice
import de.felixlf.gradingscale2.db.convergence.TeacherLedger
import de.felixlf.gradingscale2.db.convergence.WaitingCheck
import de.felixlf.gradingscale2.db.restore.RestorePlan.Companion.isAlive
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private typealias Rows = List<Pair<String, JsonObject>>

/**
 * The script writes an account in parts, and a round that asked for the pause just before it may pull while it runs. Such a
 * device takes over half a restore under the old epoch. Nothing may come of it: no tombstone of its own, no grade set aside.
 */
class RestoreRunTest {
    private val gradeRow = SyncCollectionType.CriterionGrades.wireName + "~"

    /**
     * An evaluation of the backup is deleted since, and a criterion, its grade and a pupil are new. The first device then pulls
     * after each part for which [pullsAfter] is true, the other one is off. Returns what is wrong in the end.
     */
    private fun problems(rowsPerPart: Int, orderOf: (Rows) -> Rows = { it }, pullsAfter: (part: Int) -> Boolean): List<Any> = runBlocking {
        DeviceGroup.open(FakeConvergenceServer(), uid = "uid-1", size = 2).use { group ->
            val teacher = TeacherAtDevice(group.worlds.first(), TeacherLedger(), Choices(Random(seed = 0)))
            group.start(teacher.ledger, teacher.choices)
            val admin = FakeAccountAdmin(checkNotNull(group.server.fake))
            val restore = AccountRestore(admin, "uid-1")
            val backup = restore.backup()
            teacher.workOnAfterTheBackup()
            group.devices.forEach { it.round() }

            restore.run(backup, rowsPerPart = rowsPerPart, orderOf = orderOf) { part ->
                if (pullsAfter(part)) group.worlds.first().puller().invoke()
            }
            val restored = RestorePlan.rowsOf(restore.backup())
            val unrest = Settling(group.devices, group.server).settle()

            unrest + differences(restored, RestorePlan.rowsOf(restore.backup())) + group.worlds.flatMap { it.problems() } +
                EqualityCheck.differences(group.worlds.associate { it.deviceId to StoredTables.of(it) })
        }
    }

    private suspend fun TeacherAtDevice.workOnAfterTheBackup() {
        save { daos.evaluationDao.deleteEvaluation("e3") }
        editRubric("r1") { rubric ->
            val (content, style) = rubric.criteria
            rubric.copy(criteria = listOf(content, style.copy(weight = 0.2), Criterion("c3", "Form", 0.2)).toPersistentList())
        }
        save { daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ana", "c3", "l1")) }
        save { daos.classDao.addMembers("k1", listOf("gil"), listOf(Student("gil", "Gil"))) }
        save { daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "gil", "c1a", "l1")) }
        assertTrue(key(SyncCollectionType.CriterionGrades, "e1", "ana", "c3") in StoredTables.of(world).keys)
    }

    /**
     * No device had anything of its own to send, but for one thing: an evaluation without its roster rows, which are in a later
     * part, gets them from the class as in any pull, and those can have other places. Who is on them is the same.
     */
    private fun differences(restored: Map<String, JsonObject>, end: Map<String, JsonObject>): List<String> =
        (restored.keys + end.keys).filter { restored[it]?.withoutPlace() != end[it]?.withoutPlace() }
            .map { "$it was written after the restore: ${restored[it]} is ${end[it]}" }

    private fun JsonObject.withoutPlace(): Any =
        if (get("c") == JsonPrimitive(SyncCollectionType.RosterRows.wireName)) {
            isAlive to (get("v") as? JsonObject)?.minus("position")
        } else {
            this
        }

    private suspend fun SyncWorld.problems(): List<Any> {
        val setAside = inStore { setAsideGrades.all() }.map { "set aside on $deviceId: ${it.grade.key}" }
        val told = notices.observe().first().map { "told on $deviceId: $it" }
        val waiting: List<ConvergenceProblem> = WaitingCheck.problems(this)
        return setAside + told + waiting + EqualityCheck.differencesToServer(this, transport)
    }

    private fun partsOfOneRow(): Int {
        var parts = 0
        problems(rowsPerPart = 1) { part ->
            parts = part
            false
        }
        return parts
    }

    @Test
    fun a_device_that_pulls_after_every_part_ends_with_the_restored_account() = listOf(1, 2, 7, 500).forEach { size ->
        assertEquals(emptyList(), problems(size) { true }, "parts of $size rows")
    }

    @Test
    fun so_does_one_that_pulls_after_any_single_part() {
        val parts = partsOfOneRow()
        assertTrue(parts > 30, "$parts")
        (1..parts).forEach { part -> assertEquals(emptyList(), problems(rowsPerPart = 1) { it == part }, "after part $part") }
    }

    /** Controls: these are what the order of the script is for, and this test would see it. */
    @Test
    fun another_order_of_the_script_does_harm() {
        val childrenFirst: (Rows) -> Rows = { rows ->
            val (living, deleted) = rows.partition { (_, row) -> row.isAlive }
            deleted.filter { it.first.startsWith(gradeRow) } + living.reversed() + deleted.filterNot { it.first.startsWith(gradeRow) }
        }
        val gradesLast: (Rows) -> Rows = { rows ->
            val (grades, others) = rows.partition { (key, row) -> key.startsWith(gradeRow) && !row.isAlive }
            others + grades
        }
        mapOf("living children first" to childrenFirst, "deleted grades last" to gradesLast).forEach { (name, order) ->
            val harm = problems(rowsPerPart = 1, orderOf = order) { true }
            assertTrue(harm.isNotEmpty(), name)
        }
    }
}
