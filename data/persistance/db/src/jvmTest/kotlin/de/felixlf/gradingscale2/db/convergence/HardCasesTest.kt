package de.felixlf.gradingscale2.db.convergence

import kotlin.test.Test

/**
 * The conflicts named in #118. What a merge does with them is proven in `TwoDevicesTest`; here real rounds, a third device and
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
}
