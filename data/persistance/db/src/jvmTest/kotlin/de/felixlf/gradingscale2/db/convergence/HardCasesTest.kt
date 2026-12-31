package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.CaptureWorld
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.convergence.HardCases.moveToScaleB
import de.felixlf.gradingscale2.db.convergence.HardCases.splitWithTextOnA1
import de.felixlf.gradingscale2.db.convergence.RubricEdits.editRubric
import de.felixlf.gradingscale2.db.convergence.ScaleActions.deleteScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.collections.immutable.persistentListOf
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The conflicts named in #118, #407 and #426. What a merge does with them is proven in `TwoDevicesTest`; here real rounds, a third device and
 * the whole [ConvergenceCheck] come on top.
 */
class HardCasesTest {
    private fun assertConverges(case: HardCase) = HardCaseRun(case, ::FakeConvergenceServer).assertConverges()

    @Test
    fun weights_of_one_rubric_edited_on_two_devices() = assertConverges(HardCases.weightsEditedTwice)

    @Test
    fun a_class_deleted_while_an_evaluation_is_made_for_it() = assertConverges(HardCases.classDeletedWhileUsed)

    @Test
    fun a_criterion_split_while_it_is_graded() = assertConverges(HardCases.criterionSplitWhileGraded)

    @Test
    fun a_scale_deleted_while_a_rubric_on_it_is_graded() = assertConverges(HardCases.scaleDeletedWhileGraded)

    @Test
    fun a_pupil_added_while_an_evaluation_is_made() = assertConverges(HardCases.pupilAddedWhileUsed)

    @Test
    fun a_rubric_deleted_while_an_evaluation_is_made_with_it() = assertConverges(HardCases.rubricDeletedWhileUsed)

    @Test
    fun a_rubric_and_its_scale_deleted_while_an_evaluation_is_made() = assertConverges(HardCases.rubricAndScaleDeletedWhileUsed)

    @Test
    fun a_rubric_deleted_between_the_pull_and_the_push_of_others() = assertConverges(HardCases.rubricDeletedInARace)

    @Test
    fun a_scale_deleted_while_a_rubric_moves_to_it() = assertConverges(HardCases.scaleDeletedWhileARubricMovesToIt)

    @Test
    fun a_rubric_that_leaves_a_deleted_scale() = assertConverges(HardCases.rubricLeavesADeletedScale)

    @Test
    fun an_evaluation_that_gets_another_rubric_while_it_is_graded() = assertConverges(HardCases.rubricChangedWhileGraded)

    /**
     * The server had a text on the levels of the old scale, and the merge dropped it. The rubric that comes back afterwards has
     * no place for it, so it comes back whole.
     */
    @Test
    fun a_rubric_that_left_its_scale_and_was_deleted_comes_back_whole() {
        val problems = SeedSuite.limited {
            val ledger = TeacherLedger()
            val choices = Choices(Random(seed = 0))
            DeviceGroup.open(FakeConvergenceServer(), uid = "left-scale", size = 3).use { group ->
                group.start(ledger, choices)
                val (laptop, phone, tablet) = group.devices
                val (atLaptop, atPhone) = group.worlds.map { TeacherAtDevice(it, ledger, choices) }
                suspend fun rounds(vararg devices: ConvergenceDevice) = devices.forEach {
                    it.round()
                    group.look(ledger)
                }
                atLaptop.save { daos.rubricDao.upsertRubric(HardCases.rubricOnScale.copy(descriptors = HardCases.textOnA1)) }
                rounds(laptop, phone, tablet)

                atLaptop.deleteScale("scale-a")
                atLaptop.moveToScaleB()
                atPhone.splitWithTextOnA1()
                rounds(phone, laptop, tablet, phone)

                atLaptop.save { daos.rubricDao.deleteRubric("r9").getOrNone() }
                atPhone.save { daos.evaluationDao.upsertEvaluation(Evaluation("e9", "r9", "New", "k1")) }
                rounds(laptop, phone, tablet)
                val found = group.ending(ledger, Tally()).problems()
                assertTrue(group.worlds.all { "r9" in StoredTables.of(it).rubrics })
                found
            }
        }
        assertEquals(emptyList(), problems)
    }

    /**
     * Two devices keep the same rubric. While one of them is about to send it, the other one has sent it and changed it: a merge
     * that does not know what was deleted would take the older version for a change of today.
     */
    @Test
    fun a_rubric_that_two_devices_keep_has_the_newer_version() {
        val problems = SeedSuite.limited {
            val ledger = TeacherLedger()
            val choices = Choices(Random(seed = 0))
            DeviceGroup.open(FakeConvergenceServer(), uid = "kept-twice", size = 3).use { group ->
                group.start(ledger, choices)
                val (laptop, phone, tablet) = group.devices
                val (atLaptop, atPhone, atTablet) = group.worlds.map { TeacherAtDevice(it, ledger, choices) }
                atLaptop.save { daos.rubricDao.upsertRubric(CaptureWorld.rubric1.copy(id = "r9", criteria = one, descriptors = noTexts)) }
                group.devices.forEach { it.round() }
                atPhone.save { daos.evaluationDao.upsertEvaluation(Evaluation("e8", "r9", "New", "k1")) }
                atTablet.save { daos.evaluationDao.upsertEvaluation(Evaluation("e9", "r9", "New", "k2")) }
                atLaptop.save { daos.rubricDao.deleteRubric("r9").getOrNone() }
                laptop.round()
                tablet.line.onPage = {
                    tablet.line.disarm()
                    phone.round()
                    atPhone.editRubric("r9") { it.copy(criteria = two) }
                    atPhone.save { daos.gradeDao.upsertCriterionGrade(CriterionGrade("e8", "ana", "n2", "l1")) }
                    phone.round()
                }
                tablet.round()
                group.look(ledger)
                group.ending(ledger, Tally()).problems()
            }
        }
        assertEquals(emptyList(), problems)
    }

    /**
     * The laptop deletes an evaluation and then its rubric, and the server refuses only the first. So the evaluation lives under a
     * dead rubric, and brings it back like any other one: the grades that the phone adds meanwhile have a place. When the server
     * takes the deletion later, the rubric stays until the teacher deletes it again.
     */
    @Test
    fun a_rubric_deleted_with_an_evaluation_that_the_server_would_not_delete() = SeedSuite.limited {
        val ledger = TeacherLedger()
        val choices = Choices(Random(seed = 0))
        val server = FakeConvergenceServer()
        DeviceGroup.open(server, uid = "refused-deletion", size = 3).use { group ->
            group.start(ledger, choices)
            val (laptop, phone, _) = group.devices
            val (atLaptop, atPhone) = listOf(laptop, phone).map { TeacherAtDevice(it.world, ledger, choices) }
            suspend fun rounds(first: ConvergenceDevice) = (listOf(first) + (group.devices - first)).forEach {
                it.round()
                group.look(ledger)
            }
            suspend fun TeacherAtDevice.grade(pupil: String) = listOf("n1", "n2").forEach { criterion ->
                assertTrue(save { daos.gradeDao.upsertCriterionGrade(CriterionGrade("e9", pupil, criterion, "l1")) })
            }
            suspend fun tables() = group.worlds.map { StoredTables.of(it) }

            val texts = persistentListOf(Descriptor("r9", "n2", "l2", "Text"))
            atLaptop.save { daos.rubricDao.upsertRubric(CaptureWorld.rubric1.copy(id = "r9", criteria = two, descriptors = texts)) }
            atLaptop.save { daos.evaluationDao.upsertEvaluation(Evaluation("e9", "r9", "New", "k1")) }
            atLaptop.grade("ana")
            rounds(first = laptop)
            val rubric = tables().map { it.rubrics.getValue("r9").parts }.distinct().single()

            atLaptop.save { daos.evaluationDao.deleteEvaluation("e9") }
            atLaptop.save { daos.rubricDao.deleteRubric("r9").getOrNone() }
            atPhone.grade("cem")
            server.fake.refusesRow = { rowKey, _ -> rowKey == "evaluations~e9" }
            repeat(2) { rounds(first = laptop) }
            server.fake.refusesRow = { _, _ -> false }

            val refused = mapOf("k1" to "e9", "status" to "FAILED", "last_error" to "REFUSED_DELETE")
            assertEquals(listOf(refused), laptop.world.driver.rows("SELECT k1, status, last_error FROM syncable"))
            assertEquals(List(3) { rubric }, tables().map { it.rubrics["r9"]?.parts })
            // The laptop's deletion took the grades that it knew, and the server took that
            val grades = listOf("n1", "n2").map { SyncRowSamples.key(SyncCollectionType.CriterionGrades, "e9", "cem", it) }.toSet()
            val stored = tables().map { device -> device.gradeValues.keys.filter { it.components.first() == "e9" }.toSet() }
            assertEquals(listOf(emptySet(), grades, grades), stored)

            assertTrue(laptop.world.notices.tryAgain(SyncRowSamples.key(SyncCollectionType.Evaluations, "e9")).isSome())
            assertEquals(emptyList(), group.ending(ledger, Tally()).problems())
            tables().forEach { assertEquals(listOf(false, true), listOf("e9" in it.rubricOfEvaluation, "r9" in it.rubrics)) }

            atLaptop.save { daos.rubricDao.deleteRubric("r9").getOrNone() }
            assertEquals(emptyList(), group.ending(ledger, Tally()).problems())
            tables().forEach { assertFalse("r9" in it.rubrics) }
        }
    }

    private companion object {
        val one = persistentListOf(Criterion("n1", "New", 1.0))
        val two = persistentListOf(Criterion("n1", "New", 0.5), Criterion("n2", "Newer", 0.5))
        val noTexts = persistentListOf<Descriptor>()
    }
}
