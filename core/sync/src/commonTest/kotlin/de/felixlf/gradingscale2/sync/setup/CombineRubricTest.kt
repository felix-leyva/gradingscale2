package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.account
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.newer
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.tombstone
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.unreadable
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.cell
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.criterion
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.damaged
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.evaluation
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.g
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.key
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.local
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.roster
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.rubric
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.scale
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.schoolClass
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.student
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.text
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Rules 4, 6, 9 and 11 for rubrics. */
class CombineRubricTest {
    private val levels = listOf(CustomLevel("high", "High", 0.5), CustomLevel("low", "Low", 0.0))
    private val withSubs = listOf(
        Criterion("m-main", "Main", 0.5, persistentListOf(criterion("m-one"), criterion("m-two"))),
        criterion("m-other"),
    )
    private val accountWithSubs = listOf(
        Criterion("t-main", "Main", 0.5, persistentListOf(criterion("t-one", "one"), criterion("t-two", "two"))),
        criterion("t-other", "other"),
    )

    private fun rubricKey(id: String) = key(SyncCollectionType.Rubrics, id)

    private fun PlanRun.rubrics() = all<SyncItem.Rubric>()

    private fun imported(id: String, criteria: List<Criterion>, levelPrefix: String) = rubric(
        id = id,
        scaleId = "s",
        name = "Essay",
        criteria = criteria,
        levels = levels.map { it.copy(id = levelPrefix + it.id) },
        descriptors = listOf(text(id, criteria.last().id, "${levelPrefix}low", "Weak")),
        share = "share",
    )

    private val mine = imported("m", withSubs, levelPrefix = "")
    private val theirs = imported("t", accountWithSubs, levelPrefix = "t-")

    private val graded = listOf(
        evaluation("e", "m"),
        roster("e", "p", leftClass = true),
        cell("e", "p", "m-two", "high", exact = 0.75),
        cell("e", "p", "m-other", "low"),
        student("p"),
        schoolClass("k"),
    )

    @Test
    fun rule_4_the_same_rubric_is_known_and_takes_the_accounts_place_in_the_list() {
        val another = rubric("a", "s", name = "Another", sortKey = 5)
        val accounts = mine.copy(sortKey = 5)
        fun signIn(place: Long) = PlanRun.of(local(mine.copy(sortKey = place), graded), account(another, accounts))
        val run = signIn(place = 5)

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(setOf(rubricKey("m")), run.knownAlive())
        listOf(4L, 6L).map { signIn(place = it) }.forEach { moved ->
            // Nothing else is written, so no evaluation, roster row or grade either.
            assertEquals(listOf<SyncItem>(accounts), moved.written)
            assertTrue(moved.removed.isEmpty())
            assertEquals(setOf(rubricKey("m")), moved.knownAlive())
            assertEquals(graded.toSet(), moved.after.rows.toSet() - accounts)
        }
    }

    /** The scale here goes for the equal one of the account, on which the account's rubric is. */
    @Test
    fun rule_4_a_rubric_on_a_scale_that_moved_takes_the_accounts_place_too() {
        fun same(id: String) = scale(id, g("Good", 0.5), g("Bad", 0.0), name = "Same")
        fun on(scaleId: String, place: Long) =
            rubric("r", scaleId, descriptors = listOf(text("r", "r-style", "$scaleId-2", "Weak")), sortKey = place)
        val rows = listOf(evaluation("e", "r"), roster("e", "p"), cell("e", "p", "r-content", "mine-1"), student("p"), schoolClass("k"))
        val accounts = on("theirs", place = 1)
        val run = PlanRun.of(local(same("mine"), on("mine", place = 7), rows), account(same("theirs"), accounts))

        assertEquals(listOf(accounts), run.rubrics())
        assertTrue(rubricKey("r") in run.knownAlive())
        assertEquals(cell("e", "p", "r-content", "theirs-1"), run.all<SyncItem.CriterionGrade>().single())
        assertEquals(same("mine").map { it.key }.toSet(), run.removed.toSet())
    }

    @Test
    fun rule_6_a_rubric_changed_on_both_sides_is_copied_under_new_ids_with_its_grades() {
        val changed = mine.copy(rubric = mine.rubric.copy(subject = "History"))
        val run = PlanRun.of(local(changed, graded), account(mine))

        val copy = run.rubrics().single().rubric
        assertTrue(copy.id != "m" && copy.allCriterionIds.none { it.startsWith("m-") })
        assertEquals("History", copy.subject)
        assertEquals("share", run.rubrics().single().sourceShareId)
        assertEquals(mine.rubric.allCriteria.map { it.name to it.weight }, copy.allCriteria.map { it.name to it.weight })
        assertTrue(copy.ownLevels.none { it.id == "high" || it.id == "low" })
        assertEquals(levels.map { it.name }, copy.ownLevels.map { it.name })
        val (high, low) = copy.ownLevels.map { it.id }
        val text = copy.descriptors.single()
        assertEquals(
            listOf(copy.id, copy.allCriteria.last().id, low, "Weak"),
            listOf(text.rubricId, text.criterionId, text.levelKey, text.text),
        )
        assertEquals(listOf(copy.id), run.all<SyncItem.Evaluation>().map { it.rubricId })
        assertEquals(listOf("e"), run.all<SyncItem.Evaluation>().map { it.id })
        val two = copy.allCriteria.single { it.name == "two" }.id
        val other = copy.allCriteria.last().id
        assertEquals(
            listOf(cell("e", "p", two, high, exact = 0.75), cell("e", "p", other, low)),
            run.all<SyncItem.CriterionGrade>(),
        )
        assertEquals(roster("e", "p", leftClass = true), run.all<SyncItem.RosterRow>().single())
        assertTrue(rubricKey("m") in run.removed)
        assertTrue(run.known.isEmpty())
    }

    @Test
    fun rule_9_a_rubric_which_the_account_deleted_comes_back() {
        val deleted = account(tombstone(rubricKey("m"), rev = 4), theirs)
        val run = PlanRun.of(local(mine, graded), deleted)

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertEquals(setOf(rubricKey("m")), run.knownDeleted())
    }

    @Test
    fun rule_11_two_imports_of_a_share_that_are_still_equal_become_the_accounts_one() {
        val distractor = imported("a", accountWithSubs.map { it.copy(id = "a-${it.id}", subCriteria = persistentListOf()) }, "a-")
        val run = PlanRun.of(local(mine, graded), account(distractor, theirs))

        assertEquals(listOf(theirs), run.rubrics())
        assertEquals(listOf("t"), run.all<SyncItem.Evaluation>().map { it.rubricId })
        assertEquals(
            listOf(cell("e", "p", "t-two", "t-high", exact = 0.75), cell("e", "p", "t-other", "t-low")),
            run.all<SyncItem.CriterionGrade>(),
        )
        assertTrue(rubricKey("m") in run.removed)
        assertEquals(setOf(rubricKey("t")), run.knownAlive())
    }

    @Test
    fun rule_11_the_levels_of_a_deleted_scale_follow_by_their_place() {
        val kept = listOf(CustomLevel("g1", "Good", 0.5))
        val here =
            rubric("m", "gone", name = "Essay", share = "share", deletedScaleLevels = kept, criteria = listOf(criterion("m-c", "c", 1.0)))
        val there = here.copy(
            rubric = here.rubric.copy(
                id = "t",
                criteria = persistentListOf(criterion("t-c", "c", 1.0)),
                deletedScaleLevels = persistentListOf(CustomLevel("h1", "Good", 0.5)),
            ),
        )
        val rows = listOf(evaluation("e", "m"), roster("e", "p"), cell("e", "p", "m-c", "g1"), student("p"), schoolClass("k"))
        val run = PlanRun.of(local(here, rows), account(there))

        assertEquals(cell("e", "p", "t-c", "h1"), run.all<SyncItem.CriterionGrade>().single())
    }

    @Test
    fun rule_11_nothing_is_paired_that_is_not_the_same() {
        val without = mine.copy(sourceShareId = null)
        val cases = listOf(
            without to theirs.copy(sourceShareId = null),
            mine to theirs.copy(sourceShareId = "another"),
            mine to theirs.copy(rubric = theirs.rubric.copy(name = "Essay 2")),
            mine to theirs.copy(rubric = theirs.rubric.copy(gradeScaleId = "another")),
            mine to theirs.copy(rubric = theirs.rubric.copy(descriptors = persistentListOf())),
            mine to theirs.copy(rubric = theirs.rubric.copy(criteria = theirs.rubric.criteria.reversed().toPersistentList())),
            mine.copy(rubric = mine.rubric.copy(isDraft = true)) to theirs.copy(rubric = theirs.rubric.copy(isDraft = true)),
            mine to theirs.copy(rubric = theirs.rubric.copy(isDraft = true)),
        )

        cases.forEach { (here, there) ->
            val run = PlanRun.of(local(here, graded), account(there))
            assertTrue(run.written.isEmpty() && run.removed.isEmpty(), "$here\n$there")
        }
    }

    @Test
    fun rule_11_pairs_each_rubric_of_the_account_once_and_never_one_whose_key_is_here() {
        val second = imported("n", withSubs.map { rename(it, "n") }, "n-")
        fun left(mineAt: Long, secondAt: Long) =
            PlanRun.of(local(mine.copy(sortKey = mineAt), second.copy(sortKey = secondAt)), account(theirs))
                .rubrics().map { it.rubric.id }.sorted()
        val byKey = PlanRun.of(local(mine, second), account(second))

        // The first in the list takes the account's, and then the first by id.
        assertEquals(listOf("n", "t"), left(mineAt = 1, secondAt = 2))
        assertEquals(listOf("m", "t"), left(mineAt = 2, secondAt = 1))
        assertEquals(listOf("n", "t"), left(mineAt = 1, secondAt = 1))
        val reversed = PlanRun.of(local(second, mine), account(theirs))
        assertEquals(listOf("n", "t"), reversed.rubrics().map { it.rubric.id }.sorted())
        assertEquals(listOf("m", "n"), byKey.rubrics().map { it.rubric.id }.sorted())
    }

    private fun rename(criterion: Criterion, prefix: String): Criterion = criterion.copy(
        id = criterion.id.replaceBefore('-', prefix),
        subCriteria = persistentListOf<Criterion>().addingAll(criterion.subCriteria.map { rename(it, prefix) }),
    )

    @Test
    fun a_rubric_which_the_account_has_but_nobody_can_read_stays_as_it_is() {
        val run = PlanRun.of(local(mine, graded), account(unreadable(rubricKey("m")), theirs))
        val sameOfNewerApp = PlanRun.of(local(mine, graded), account(newer(mine.copy(sortKey = 9))))

        assertTrue(run.steps.isEmpty())
        assertTrue(sameOfNewerApp.steps.isEmpty())
    }

    /** Kept, it would be written over the one of the newer app, and the evaluations there would follow another rubric. */
    @Test
    fun a_rubric_which_a_newer_app_changed_is_kept_twice() {
        val changed = mine.copy(rubric = mine.rubric.copy(name = "New"))
        val run = PlanRun.of(local(mine, graded), account(newer(changed)))

        val copy = run.all<SyncItem.Rubric>().single()
        assertTrue(copy.rubric.id != "m")
        assertEquals(mine.rubric.name, copy.rubric.name)
        assertTrue(rubricKey("m") in run.removed && run.known.isEmpty())
    }

    /** The account's rubric is taken to be on the old scale, whose key the scale here has left. */
    @Test
    fun a_rubric_that_follows_a_copied_scale_leaves_the_key_of_one_that_nobody_can_read() {
        val here = local(scale("s", g("1", 0.9)), rubric("r", "s"))
        val run = PlanRun.of(here, account(scale("s", g("1", 0.8)), unreadable(rubricKey("r"))))

        val copy = run.all<SyncItem.Rubric>().single().rubric
        assertTrue(copy.id != "r" && copy.gradeScaleId != "s")
        assertTrue(run.known.isEmpty())
    }

    /** A damaged rubric may be the teacher's work: without this it goes with the first pull. */
    @Test
    fun a_damaged_rubric_that_the_account_deleted_is_revived_too() {
        val here = local(damaged = listOf(damaged("d", "s", "d-c")))

        assertEquals(setOf(rubricKey("d")), PlanRun.of(here, account(tombstone(rubricKey("d")))).knownDeleted())
        assertTrue(PlanRun.of(here, account()).steps.isEmpty())
    }

    /** Ids which cannot be rewritten: the rubric and what it points at stay. */
    @Test
    fun a_rubric_with_a_blank_id_is_not_touched() {
        val blank = rubric("m", "s", criteria = listOf(criterion("", "a"), criterion("m-b", "b")))
        val run = PlanRun.of(local(blank), account(rubric("m", "s", name = "Other")))
        val elsewhere = PlanRun.of(local(blank), account(blank.copy(sortKey = 9)))

        assertTrue(run.written.isEmpty() && run.removed.isEmpty())
        assertTrue(elsewhere.steps.isEmpty())
    }

    @Test
    fun rule_11_takes_the_first_of_two_equal_rubrics_of_the_account() {
        val other = imported("u", accountWithSubs.map { rename(it, "u") }, "u-")
        fun taken(theirsAt: Long, otherAt: Long, reversed: Boolean = false): String {
            val both = listOf(theirs.copy(sortKey = theirsAt), other.copy(sortKey = otherAt))
            return PlanRun.of(local(mine), account(if (reversed) both.reversed() else both)).rubrics().single().rubric.id
        }

        assertEquals("t", taken(theirsAt = 1, otherAt = 2))
        assertEquals("u", taken(theirsAt = 2, otherAt = 1))
        assertEquals("t", taken(theirsAt = 1, otherAt = 1))
        assertEquals("t", taken(theirsAt = 1, otherAt = 1, reversed = true))
    }
}
