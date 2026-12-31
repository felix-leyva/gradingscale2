package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.account
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.broken
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.newer
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.tombstone
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.unreadable
import de.felixlf.gradingscale2.sync.setup.ExampleFixtures.changed
import de.felixlf.gradingscale2.sync.setup.ExampleFixtures.english
import de.felixlf.gradingscale2.sync.setup.ExampleFixtures.german
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.builtIn
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.cell
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.damaged
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.evaluation
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.key
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.local
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.roster
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.rubric
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.schoolClass
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.student
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The preinstalled example, which two devices have under one key although they never met. */
class CombineExampleTest {
    private val example = ExampleFixtures.key
    private val renamed = german().changed { copy(name = "Mein Vortrag") }

    /** An evaluation with the example. */
    private val graded: List<SyncItem> = listOf(
        student("p"),
        schoolClass("k"),
        evaluation("e", ExampleFixtures.ID),
        roster("e", "p"),
        cell("e", "p", "${ExampleFixtures.ID}-c1", "${ExampleFixtures.ID}-l1"),
    )

    private fun PlanRun.example() = row(example) as SyncItem.Rubric?

    private fun PlanRun.rubrics() = all<SyncItem.Rubric>()

    private fun PlanRun.assertNothingChanges() =
        assertTrue(written.isEmpty() && removed.isEmpty() && known.isEmpty(), "$written $removed $known")

    @Test
    fun an_untouched_example_goes_up_to_an_empty_account() {
        PlanRun.of(local(builtIn(), german()), account()).assertNothingChanges()
    }

    @Test
    fun for_an_untouched_example_the_account_has_the_say_whatever_it_made_of_its_own() = listOf(
        german(),
        german(sortKey = 7),
        english(sortKey = 7),
        renamed.copy(sortKey = 7),
        renamed.copy(sourceShareId = "share"),
    ).forEach { theirs ->
        val run = PlanRun.of(local(builtIn(), builtIn(SetupFixtures.OTHER_BUILT_IN), german()), account(theirs, student("t")))

        assertEquals(listOf(theirs), run.rubrics())
        assertEquals(setOf(example), run.knownAlive())
    }

    @Test
    fun an_untouched_example_that_the_account_deleted_goes_here_too_and_is_known_as_deleted() {
        val run = PlanRun.of(local(german()), account(tombstone(example, rev = 4), student("t")))

        assertEquals(listOf(example), run.removed)
        assertEquals(setOf(example), run.knownDeleted())
        assertTrue(run.written.isEmpty() && run.knownAlive().isEmpty())
    }

    @Test
    fun an_untouched_example_goes_if_the_account_has_data_but_no_example() {
        val rubricOfTeacher = rubric("r", "s")
        val run = PlanRun.of(local(rubricOfTeacher, german()), account(student("t")))

        assertEquals(listOf(rubricOfTeacher), run.rubrics())
        assertTrue(run.known.isEmpty())
    }

    /** Known as alive without a stored row would delete it for all devices. */
    @Test
    fun an_untouched_example_goes_without_a_trace_if_nobody_can_read_the_one_of_the_account() = listOf(
        unreadable(example),
        newer(german()),
        newer(renamed),
    ).forEach { theirs ->
        val run = PlanRun.of(local(german()), account(theirs))

        assertEquals(listOf(example), run.removed)
        assertTrue(run.known.isEmpty() && run.written.isEmpty())
    }

    /** It would otherwise be sent over what another device changes before the first pull here. */
    @Test
    fun an_example_of_the_teacher_with_the_accounts_content_takes_its_row_and_keeps_its_evaluations() {
        val cases = listOf(
            local(renamed, graded) to renamed.copy(sortKey = 7),
            local(renamed) to renamed.copy(sortKey = 7),
            local(german(), graded) to german(sortKey = 7),
        )

        cases.forEach { (here, theirs) ->
            val run = PlanRun.of(here, account(theirs, evaluation("t", ExampleFixtures.ID), schoolClass("k")))

            assertEquals(listOf(theirs), run.rubrics())
            assertEquals(setOf(example), run.knownAlive() - key(SyncCollectionType.Classes, "k"))
            assertEquals(here.rows.filterIsInstance<SyncItem.CriterionGrade>(), run.all<SyncItem.CriterionGrade>())
        }
    }

    @Test
    fun an_example_of_the_teacher_is_sent_over_an_untouched_one_of_the_account() {
        val shared = renamed.copy(sourceShareId = "share")
        listOf(renamed to german(), renamed to english(7), german() to english(), german().copy(sourceShareId = "s") to german())
            .forEach { (mine, theirs) ->
                val run = PlanRun.of(local(mine, graded), account(theirs, student("t")))

                assertTrue(run.written.isEmpty() && run.removed.isEmpty(), "$mine")
                assertEquals(listOf(mine), run.rubrics())
                assertEquals(setOf(example), run.knownAlive())
            }
        assertEquals(shared, PlanRun.of(local(shared), account(german())).example())
    }

    @Test
    fun an_example_that_the_teacher_changed_on_both_sides_or_that_the_account_uses_is_kept_twice() {
        val other = evaluation("t", ExampleFixtures.ID)
        val cases: List<List<Any>> = listOf(
            listOf(german().changed { copy(subject = "Deutsch") }),
            listOf(german().copy(sourceShareId = "share")),
            listOf(german(), other),
            listOf(newer(german())),
            listOf(german(), unreadable(key(SyncCollectionType.Evaluations, "t"))),
            listOf(german(), newer(evaluation("t", "r"))),
        )

        cases.forEach { theirs ->
            val run = PlanRun.of(local(renamed, graded), account(theirs))
            val copy = run.rubrics().single().rubric

            assertEquals(renamed.rubric.name, copy.name)
            assertTrue(copy.id != ExampleFixtures.ID && example in run.removed && run.knownAlive().isEmpty(), "$theirs")
            assertEquals(copy.id, run.all<SyncItem.Evaluation>().single().rubricId)
            assertEquals(1, run.all<SyncItem.CriterionGrade>().size)
        }
    }

    /** A row whose key nobody can name may be an evaluation with it. */
    @Test
    fun a_row_without_a_name_keeps_the_accounts_example_from_being_replaced() {
        val run = PlanRun.of(local(renamed), account(german(), broken = listOf(broken("nothing"))))

        assertTrue(run.rubrics().single().rubric.id != ExampleFixtures.ID)
    }

    @Test
    fun an_example_of_the_teacher_comes_back_or_stays_as_any_rubric_does() {
        val deleted = PlanRun.of(local(renamed, graded), account(tombstone(example)))
        assertEquals(renamed, deleted.example())
        assertEquals(setOf(example), deleted.knownDeleted())

        listOf(account(student("t")), account(newer(renamed)), account(unreadable(example))).forEach {
            PlanRun.of(local(renamed), it).assertNothingChanges()
        }
    }

    @Test
    fun a_damaged_example_is_not_touched() {
        val here = local(damaged = listOf(damaged(ExampleFixtures.ID, SetupFixtures.BUILT_IN)))

        PlanRun.of(here, account(german())).assertNothingChanges()
        PlanRun.of(here, account(student("t"))).assertNothingChanges()
    }

    @Test
    fun another_rubric_with_the_content_of_the_example_is_settled_like_any_other() {
        val imported = german().changed { copy(id = "example-3f0a") }
        val run = PlanRun.of(local(imported), account(student("t")))

        run.assertNothingChanges()
        assertEquals(listOf(imported), run.rubrics())
    }

    // Its scale

    private val scaleId = SetupFixtures.BUILT_IN
    private val scaleRow = key(SyncCollectionType.GradeScales, scaleId)
    private val shippedScale = builtIn()
    private val editedHere = builtIn().map { if (it is SyncItem.GradeScale) it.copy(name = "Here") else it }
    private val editedThere = builtIn().map { if (it is SyncItem.GradeScale) it.copy(name = "There") else it }
    private val anotherOnIt = rubric("r", scaleId)

    private fun keysOf(rows: List<SyncItem>): Set<RowKey> = rows.map { it.key }.toSet()

    @Test
    fun an_untouched_example_does_not_make_its_scale_the_teachers() {
        val run = PlanRun.of(local(shippedScale, german()), account(editedThere, german()))
        val gone = PlanRun.of(local(shippedScale, german()), account(german(), keysOf(shippedScale).map { tombstone(it) }))
        val copied = PlanRun.of(local(shippedScale, german(), anotherOnIt), account(editedThere, german()))

        assertEquals(editedThere.toSet(), run.after.rows.filterNot { it is SyncItem.Rubric }.toSet())
        assertEquals(listOf<SyncItem>(german()), gone.after.rows)
        val names = copied.all<SyncItem.GradeScale>().associate { it.name to it.id }
        assertEquals(setOf("Shipped $scaleId", "There"), names.keys)
        assertEquals(names["Shipped $scaleId"], copied.rubrics().single { it.rubric.id == "r" }.rubric.gradeScaleId)
        assertEquals(names["There"], checkNotNull(copied.example()).rubric.gradeScaleId)
    }

    @Test
    fun an_untouched_example_of_the_account_does_not_keep_a_scale_that_was_changed_here_from_being_sent() {
        val run = PlanRun.of(local(editedHere, german()), account(shippedScale, german()))
        val used = PlanRun.of(local(editedHere, german()), account(shippedScale, german(), anotherOnIt))
        val hidden = PlanRun.of(
            local(editedHere, german()),
            account(shippedScale, german(), unreadable(key(SyncCollectionType.Evaluations, "t"))),
        )

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(keysOf(shippedScale) + example, run.knownAlive())
        listOf(used, hidden).forEach { copy ->
            assertEquals(setOf("Here", "Shipped $scaleId"), copy.all<SyncItem.GradeScale>().map { it.name }.toSet())
        }
    }

    /** Known: the account's scale could be one grade short, so the example has none until the first pull brings it. */
    @Test
    fun an_untouched_example_waits_for_its_scale_if_the_changed_one_moves_because_of_a_hidden_grade() {
        val hidden = unreadable(key(SyncCollectionType.Grades, "$scaleId-extra"))
        val run = PlanRun.of(local(editedHere, german()), account(shippedScale, german(), hidden))

        val copy = run.all<SyncItem.GradeScale>().single()
        assertTrue(copy.name == "Here" && copy.id != scaleId)
        assertEquals(keysOf(editedHere), run.removed.toSet())
        assertEquals(german(), run.example())
        assertEquals(scaleId, run.example()?.rubric?.gradeScaleId)
        assertEquals(setOf(example), run.knownAlive())
    }

    @Test
    fun an_example_on_a_scale_that_was_changed_on_both_sides_follows_the_accounts() {
        val run = PlanRun.of(local(editedHere, german(), anotherOnIt), account(editedThere, german()))

        assertEquals(editedThere.toSet(), run.after.rows.filter { it.key in keysOf(editedThere) }.toSet())
        assertEquals(scaleId, run.example()?.rubric?.gradeScaleId)
        assertEquals(keysOf(editedThere) + example, run.knownAlive())
        val mine = run.all<SyncItem.GradeScale>().single { it.name == "Here" }.id
        assertEquals(mine, run.rubrics().single { it.rubric.id == "r" }.rubric.gradeScaleId)
    }

    private val ownScale = SetupFixtures.scale("t", SetupFixtures.g("1", 0.5), SetupFixtures.g("2", 0.0))
    private val onOwnScale = german().changed { copy(gradeScaleId = "t") }

    @Test
    fun the_accounts_example_brings_its_scale_along() {
        val distractor = SetupFixtures.scale("a", SetupFixtures.g("1", 0.5))
        val run = PlanRun.of(local(shippedScale, german()), account(distractor, ownScale, onOwnScale, shippedScale))

        assertEquals(shippedScale.toSet() + ownScale + onOwnScale, run.after.rows.toSet())
        assertEquals(keysOf(shippedScale + ownScale) + example, run.knownAlive())
    }

    @Test
    fun a_scale_that_is_here_already_only_takes_the_accounts_place_beside_the_example() {
        val mine = ownScale.map { if (it is SyncItem.GradeScale) it.copy(sortKey = 9) else it }
        val run = PlanRun.of(local(mine, german()), account(ownScale, onOwnScale))

        assertEquals(listOf(ownScale.first(), onOwnScale), run.written)
    }

    /** Any unreadable grade may be one of this scale: with one less it would show wrong grades until the download. */
    @Test
    fun a_scale_that_may_be_incomplete_waits_for_the_download() = listOf(
        listOf(ownScale, unreadable(key(SyncCollectionType.Grades, "x"))),
        listOf(ownScale.dropLast(1), newer(ownScale.last())),
        listOf(newer(ownScale.first()), ownScale.drop(1)),
        listOf(ownScale.drop(1), tombstone(ownScale.first().key)),
    ).forEach { theirs ->
        val run = PlanRun.of(local(german()), account(theirs, onOwnScale))

        assertEquals(listOf<SyncItem>(onOwnScale), run.after.rows, "$theirs")
        assertEquals(setOf(example), run.knownAlive())
    }

    /** Another rubric uses it, so the scale moves to a new key and the example of the teacher with it. */
    @Test
    fun an_example_whose_scale_is_copied_keeps_its_key_and_its_evaluations_and_is_sent() {
        val run = PlanRun.of(local(editedHere, renamed, anotherOnIt, graded), account(editedThere, german()))

        val copiedScale = run.all<SyncItem.GradeScale>().single()
        assertTrue(copiedScale.name == "Here" && scaleRow in run.removed)
        assertEquals(renamed.changed { copy(gradeScaleId = copiedScale.id) }, run.example())
        assertEquals(graded.toSet(), run.after.rows.filter { it in graded }.toSet())
        assertEquals(setOf(example), run.knownAlive())
    }

    @Test
    fun a_used_example_whose_scale_is_copied_is_no_longer_the_same_as_the_accounts() {
        val run = PlanRun.of(
            local(editedHere, german(), graded),
            account(editedThere, german(), evaluation("t", ExampleFixtures.ID)),
        )

        assertTrue(run.rubrics().single().rubric.id != ExampleFixtures.ID)
    }
}
