package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.account
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.broken
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.tombstone
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.unreadable
import de.felixlf.gradingscale2.sync.setup.ExampleFixtures.changed
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.BUILT_IN
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.OTHER_BUILT_IN
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.builtIn
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.damaged
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.evaluation
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.g
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.key
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.local
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.rubric
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.scale
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.schoolClass
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.student
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Whether a side has work of a teacher: saying "no" wrongly would upload or combine without asking. */
class OwnDataTest {
    private val shippedContent = ExampleFixtures.content

    private fun isOwn(vararg rows: Any) = OwnData.isIn(local(*rows), shippedContent)

    private val shipped = builtIn()
    private val scale = shipped.first() as SyncItem.GradeScale
    private val grades = shipped.drop(1).filterIsInstance<SyncItem.Grade>()

    @Test
    fun untouched_built_in_scales_are_none_wherever_they_stand_in_the_list() {
        assertFalse(isOwn(shipped, builtIn(OTHER_BUILT_IN, sortKey = 7)))
        assertFalse(isOwn(builtIn(sortKey = 9)))
        assertFalse(isOwn(listOf(scale) + grades.reversed()))
        assertFalse(isOwn())
    }

    @Test
    fun a_built_in_scale_with_any_change_is_the_teachers() = listOf(
        listOf(scale.copy(name = "Renamed")) + grades,
        listOf(scale.copy(totalPoints = 20.0)) + grades,
        listOf(scale.copy(sourceShareId = "share")) + grades,
        listOf(scale) + grades.map { if (it == grades[1]) it.copy(name = "3") else it },
        listOf(scale) + grades.map { if (it == grades[1]) it.copy(percentage = 0.51) else it },
        listOf(scale) + grades.map { if (it == grades[1]) it.copy(id = "other") else it },
        listOf(scale) + grades.dropLast(1),
        listOf(scale) + grades + SyncItem.Grade("extra", "7", 0.1, BUILT_IN, 9),
        listOf(scale),
    ).forEach { assertTrue(isOwn(builtIn(OTHER_BUILT_IN), it), "$it") }

    @Test
    fun any_rubric_class_pupil_evaluation_or_own_scale_is_the_teachers() {
        assertTrue(isOwn(rubric("r", "s", isDraft = true)))
        assertTrue(isOwn(schoolClass("k")))
        assertTrue(isOwn(student("p")))
        assertTrue(isOwn(rubric("r", "s"), evaluation("e", "r")))
        assertTrue(isOwn(builtIn(), scale("s", g("1", 0.0))))
        assertTrue(OwnData.isIn(local(damaged = listOf(damaged("r", "s"))), shippedContent))
    }

    @Test
    fun an_account_with_untouched_built_in_scales_and_tombstones_only_has_no_data() {
        val tombstones = listOf(tombstone(key(SyncCollectionType.Students, "p")), tombstone(key(SyncCollectionType.Rubrics, "r")))

        assertFalse(OwnData.isIn(account(), shippedContent))
        assertFalse(OwnData.isIn(account(builtIn(), tombstones), shippedContent))
        assertTrue(OwnData.isIn(account(builtIn(), student("p")), shippedContent))
        assertTrue(OwnData.isIn(account(scale("s", g("1", 0.0))), shippedContent))
    }

    @Test
    fun the_untouched_example_is_none_in_any_language_and_wherever_it_stands_in_the_list() {
        listOf(ExampleFixtures.german(), ExampleFixtures.english(), ExampleFixtures.german(sortKey = 99)).forEach {
            assertFalse(isOwn(builtIn(), it), "$it")
            assertFalse(OwnData.isIn(account(builtIn(), it), shippedContent), "$it")
        }
    }

    @Test
    fun an_example_that_somebody_changed_or_uses_is_the_teachers() {
        val example = ExampleFixtures.german()
        listOf(
            listOf(example.changed { copy(name = "Renamed") }),
            listOf(example.changed { copy(gradeScaleId = OTHER_BUILT_IN) }),
            listOf(example.copy(sourceShareId = "share")),
            listOf(example.changed { copy(id = "example-3f0a") }),
            listOf(example, evaluation("e", ExampleFixtures.ID)),
        ).forEach {
            assertTrue(isOwn(it), "$it")
            assertTrue(OwnData.isIn(account(it), shippedContent), "$it")
        }
    }

    /** The file of the example could not be read: a question is better than a lost edit. */
    @Test
    fun without_the_shipped_examples_an_example_is_the_teachers() {
        val withoutExamples = ShippedContent(SetupFixtures.shipped, persistentListOf())

        assertTrue(OwnData.isIn(local(ExampleFixtures.german()), withoutExamples))
        assertFalse(OwnData.isIn(local(builtIn()), withoutExamples))
    }

    @Test
    fun an_account_of_which_nothing_can_be_read_has_data() {
        val children = account(unreadable(key(SyncCollectionType.CriterionGrades, "e", "p", "c")))

        assertTrue(OwnData.isIn(children, shippedContent))
        assertTrue(OwnData.isIn(account(broken = listOf(broken("nothing"))), shippedContent))
    }
}
