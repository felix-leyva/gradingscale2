package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.CaptureWorld
import de.felixlf.gradingscale2.db.convergence.RubricEdits.editRubric
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import kotlinx.collections.immutable.persistentListOf
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The conflicts named in #118 and #407. What a merge does with them is proven in `TwoDevicesTest`; here real rounds, a third device and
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

    private companion object {
        val one = persistentListOf(Criterion("n1", "New", 1.0))
        val two = persistentListOf(Criterion("n1", "New", 0.5), Criterion("n2", "Newer", 0.5))
        val noTexts = persistentListOf<Descriptor>()
    }
}
