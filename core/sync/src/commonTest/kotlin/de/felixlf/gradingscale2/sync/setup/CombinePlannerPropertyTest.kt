package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What has to hold whatever is on the two sides. Seeded, so that a failure names the case which shows it. */
class CombinePlannerPropertyTest {
    private val builtInIds = setOf(SetupFixtures.BUILT_IN, SetupFixtures.OTHER_BUILT_IN)

    private fun forEachSignIn(check: (PlanRun, RandomSignIn, String) -> Unit) = (0 until CASES).forEach { seed ->
        val signIn = RandomSignIn(seed)
        val run = runCatching { PlanRun.of(signIn.local.asLocal(), signIn.account.asAccount()) }
        // Also asserts that every step can be written when it comes and that nothing in use is removed.
        check(run.getOrElse { throw AssertionError("seed $seed", it) }, signIn, "seed $seed")
    }

    /** Not a test of the planner: without these cases the tests below would prove nothing. */
    @Test
    fun the_generated_cases_reach_the_rules() {
        var copies = 0
        var rubricTwins = 0
        var scaleTwins = 0
        var deletions = 0
        var revived = 0
        var stale = 0
        forEachSignIn { run, signIn, _ ->
            copies += run.written.count { it is SyncItem.Evaluation && it.id.startsWith("new-") }
            rubricTwins += run.written.count { it is SyncItem.Rubric && it.rubric.id.endsWith("-twin") }
            scaleTwins += run.written.count { it is SyncItem.GradeScale && it.id.endsWith("-twin") }
            deletions += run.knownAlive().count { it.collection == SyncCollectionType.Grades && run.row(it) == null }
            revived += run.knownDeleted().size
            stale += staleKeys(signIn).size
        }
        val counts = listOf(copies, rubricTwins, scaleTwins, deletions, revived, stale)
        assertTrue(counts.all { it > 20 }, "$counts")
    }

    @Test
    fun every_reference_resolves_afterwards() = forEachSignIn { run, _, seed ->
        val keys = run.after.storedKeys
        val wasStored = run.before.rowsByKey.keys
        run.after.rows.forEach { row ->
            val needed = when (row) {
                is SyncItem.Grade -> row.parents
                is SyncItem.CriterionGrade, is SyncItem.RosterRow, is SyncItem.ClassMember, is SyncItem.Evaluation -> row.parents
                is SyncItem.Rubric, is SyncItem.GradeScale, is SyncItem.SchoolClass, is SyncItem.Student -> emptyList<RowKey>()
            }
            assertTrue(needed.all { it in keys }, "$seed: $row")
        }
        val hadScale = run.before.storedRubrics.filter { scaleKey(it.gradeScaleId) in wasStored }.map { it.id }.toSet()
        val lostScale = run.after.storedRubrics.filter { it.id in hadScale && scaleKey(it.gradeScaleId) !in keys }
        assertTrue(lostScale.isEmpty(), seed)
    }

    @Test
    fun no_grade_that_is_used_has_a_criterion_which_its_rubric_does_not_have() = forEachSignIn { run, _, seed ->
        val rubricOf = run.all<SyncItem.Evaluation>().associate { it.id to run.after.rubricsById.getValue(it.rubricId) }
        run.all<SyncItem.CriterionGrade>().forEach {
            assertTrue(it.criterionId in rubricOf.getValue(it.evaluationId).leafCriterionIds, "$seed: $it")
        }
    }

    /** The end of the first sync: the account's rows, and over them what is stored here afterwards. */
    @Test
    fun no_value_of_either_side_disappears() = forEachSignIn { run, signIn, seed ->
        val end = Meanings(endOfFirstSync(run, signIn))
        val goneEverywhere = run.knownAlive().filter { it !in run.after.rowsByKey }.toSet()

        val stale = staleKeys(signIn)
        val mine = Meanings(signIn.local.rows.filterNot { it.key in stale })
        val account = Meanings(signIn.account.rows.filterNot { it.key in goneEverywhere })
        listOf(mine, account).forEach { side ->
            val endCells = end.cells()
            assertEquals(emptyList(), side.cells().filterNot { it.isIn(endCells) }, "$seed: grades")
            val endTexts = end.texts()
            assertEquals(emptyList(), side.texts().filterNot { it.isIn(endTexts) }, "$seed: texts")
            assertEquals(emptySet(), side.rubricNames() - end.rubricNames(), "$seed: rubrics")
            assertEquals(emptySet(), side.scaleGrades() - end.scaleGrades(), "$seed: scales")
        }
    }

    /** A damaged rubric has no words to compare: its grades have to stay as they are, under some evaluation. */
    @Test
    fun the_grades_of_a_damaged_rubric_stay() = forEachSignIn { run, signIn, seed ->
        val damaged = signIn.local.damaged.map { it.id }.toSet()
        val evaluations = signIn.local.rows.filterIsInstance<SyncItem.Evaluation>().filter { it.rubricId in damaged }.map { it.id }
        val stale = staleKeys(signIn)
        val after = run.all<SyncItem.CriterionGrade>().map { it.copy(evaluationId = "") }.toSet()
        signIn.local.rows.filterIsInstance<SyncItem.CriterionGrade>()
            .filter { it.evaluationId in evaluations && it.key !in stale }
            .forEach { grade ->
                val same = after.any { it.studentId == grade.studentId && it.criterionId == grade.criterionId }
                assertTrue(same, "$seed: $grade")
            }
    }

    @Test
    fun only_stored_rows_are_known_as_alive_but_for_the_grades_that_rule_5_removes() = forEachSignIn { run, signIn, seed ->
        val unstored = run.knownAlive().filter { it !in run.after.storedKeys }
        val untouched = signIn.account.rows.filterIsInstance<SyncItem.Grade>().filter { it.scaleId in builtInIds }.map { it.key }
        assertTrue(unstored.all { it in untouched }, "$seed: $unstored")
    }

    @Test
    fun every_row_that_is_here_afterwards_and_that_the_account_deleted_is_revived() = forEachSignIn { run, signIn, seed ->
        val stored = run.after.storedKeys
        assertEquals(signIn.account.deleted.filter { it in stored }.toSet(), run.knownDeleted(), seed)
    }

    /**
     * Once the account's rows are here too, the same account leads to no further step: no difference under a key was left
     * to the engine which should have been kept twice.
     */
    @Test
    fun a_second_look_at_the_same_account_after_the_first_sync_changes_nothing() = forEachSignIn { run, signIn, seed ->
        val end = endOfFirstSync(run, signIn)
        val damaged = run.after.storedRubrics.filter { stored -> end.none { it is SyncItem.Rubric && it.rubric.id == stored.id } }
        val second = PlanRun.of(
            SetupFixtures.local(end, damaged = damaged),
            signIn.account.asAccount(),
            newId = { error("$seed: copies again") },
        )
        assertTrue(second.written.isEmpty() && second.removed.isEmpty(), "$seed: ${second.written} ${second.removed}")
    }

    /**
     * The account's rows but for those that rule 5 deletes, under what is stored here. A grade whose criterion its
     * rubric no longer has would be parked by the engine, and is not among them.
     */
    private fun endOfFirstSync(run: PlanRun, signIn: RandomSignIn): List<SyncItem> {
        val stored = run.after.rowsByKey
        val goneEverywhere = run.knownAlive().filter { it !in stored }.toSet()
        val rows = (signIn.account.rows.associateBy { it.key } - goneEverywhere + stored).values.toList()
        val leaves = run.after.storedRubrics.associate { it.id to it.leafCriterionIds } +
            rows.filterIsInstance<SyncItem.Rubric>().associate { it.rubric.id to it.rubric.leafCriterionIds }
        val rubricOf = rows.filterIsInstance<SyncItem.Evaluation>().associate { it.id to it.rubricId }
        return rows.filterNot { it is SyncItem.CriterionGrade && it.criterionId !in leaves[rubricOf[it.evaluationId]].orEmpty() }
    }

    private fun staleKeys(signIn: RandomSignIn): Set<RowKey> {
        val local = signIn.local.asLocal()
        val rubricOf = signIn.local.rows.filterIsInstance<SyncItem.Evaluation>().associate { it.id to it.rubricId }
        return signIn.local.rows.filterIsInstance<SyncItem.CriterionGrade>()
            .filterNot { it.criterionId in local.rubricsById.getValue(rubricOf.getValue(it.evaluationId)).leafCriterionIds }
            .map { it.key }
            .toSet()
    }

    private fun scaleKey(id: String) = SetupFixtures.key(SyncCollectionType.GradeScales, id)

    private companion object {
        const val CASES = 600
    }
}
