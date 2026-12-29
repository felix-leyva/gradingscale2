package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.StoredRubric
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
        var newer = 0
        var malformed = 0
        var copiedBuiltIns = 0
        var pinnedNewer = 0
        forEachSignIn { run, signIn, _ ->
            copies += run.written.count { it is SyncItem.Evaluation && it.id.startsWith("new-") }
            rubricTwins += run.written.count { it is SyncItem.Rubric && it.rubric.id.endsWith("-twin") }
            scaleTwins += run.written.count { it is SyncItem.GradeScale && it.id.endsWith("-twin") }
            deletions += run.knownAlive().count { it.collection == SyncCollectionType.Grades && run.row(it) == null }
            revived += run.knownDeleted().size
            stale += staleKeys(signIn).size
            newer += signIn.account.newer.size
            malformed += signIn.account.malformed.size
            copiedBuiltIns += run.written.count { it is SyncItem.GradeScale && it.id.startsWith("new-") && it.name.startsWith("Shipped") }
            pinnedNewer += signIn.local.damaged.map { scaleKey(it.gradeScaleId) }.toSet().count { it in signIn.account.newer }
        }
        val counts = listOf(copies, rubricTwins, scaleTwins, deletions, revived, stale, newer, malformed, copiedBuiltIns, pinnedNewer)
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

    /**
     * Both at the end of the first sync. On this device: the account's rows that can be decoded, and over them what is stored
     * here. On the server: all of the account's rows, and over them what is sent, also what waits until this app knows the
     * schema of the row there. Not what is under a malformed one: the known limit.
     */
    @Test
    fun no_value_of_either_side_disappears() = forEachSignIn { run, signIn, seed ->
        val end = Meanings(endOfFirstSync(run, signIn))
        val server = Meanings(serverAfterFirstSync(run, signIn))
        val stale = staleKeys(signIn)
        val mine = Meanings(signIn.local.rows.filterNot { it.key in stale })
        assertAllIn(end, mine, "$seed, here")
        assertAllIn(end, Meanings(placeable(signIn.account.appliedRows)), "$seed, account on this device")
        assertAllIn(server, Meanings(signIn.account.rows), "$seed, account on the server")
    }

    /** One more, one less or another percentage would change the results of its evaluations. A damaged rubric has none. */
    @Test
    fun the_scale_of_a_rubric_here_has_the_same_grades_after_the_first_sync() = forEachSignIn { run, signIn, seed ->
        val end = endOfFirstSync(run, signIn)
        assertEquals(scalesInUse(signIn.local.rows, signIn.local.rows), scalesInUse(run.after.rows, end), seed)
    }

    @Test
    fun the_scale_of_a_rubric_of_the_account_has_the_same_grades_on_the_server() = forEachSignIn { run, signIn, seed ->
        val rows = signIn.account.rows
        assertEquals(scalesInUse(rows, rows), scalesInUse(rows, serverAfterFirstSync(run, signIn)), seed)
    }

    /** The grades of the scale of each of the [rubrics]. Under which ids they are does not matter; a list, as two may agree. */
    private fun scalesInUse(rubrics: List<SyncItem>, rows: List<SyncItem>): List<String> {
        val grades = rows.filterIsInstance<SyncItem.Grade>().groupBy { it.scaleId }
        return rubrics.filterIsInstance<SyncItem.Rubric>().map { it.rubric }.map { rubric ->
            val scale = grades[rubric.gradeScaleId].orEmpty().map { it.name to it.percentage }
            "${rubric.name}: ${scale.sortedWith(compareBy({ it.second }, { it.first }))}"
        }.sorted()
    }

    private fun assertAllIn(end: Meanings, side: Meanings, case: String) {
        val endCells = end.cells()
        assertEquals(emptyList(), side.cells().filterNot { it.isIn(endCells) }, "$case: grades")
        val endTexts = end.texts()
        assertEquals(emptyList(), side.texts().filterNot { it.isIn(endTexts) }, "$case: texts")
        assertEquals(emptySet(), side.rubricNames() - end.rubricNames(), "$case: rubrics")
        assertEquals(emptySet(), side.ownScaleGrades() - end.scaleGrades(), "$case: scales")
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
        val used = signIn.account.rows.filterIsInstance<SyncItem.Rubric>().map { it.rubric.gradeScaleId }.toSet()
        val untouched = signIn.account.rows.filterIsInstance<SyncItem.Grade>()
            .filter { it.scaleId in builtInIds && it.scaleId !in used }
            .map { it.key }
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

    /** The account's rows but for those that rule 5 deletes, under what is stored here. */
    private fun endOfFirstSync(run: PlanRun, signIn: RandomSignIn): List<SyncItem> {
        val stored = run.after.rowsByKey
        val rows = (signIn.account.appliedRows.associateBy { it.key } - goneEverywhere(run) + stored).values.toList()
        return placeable(rows, run.after.storedRubrics)
    }

    private fun serverAfterFirstSync(run: PlanRun, signIn: RandomSignIn): List<SyncItem> =
        (signIn.account.rows.associateBy { it.key } - goneEverywhere(run) + (run.after.rowsByKey - signIn.account.malformed))
            .values.toList()

    private fun goneEverywhere(run: PlanRun): Set<RowKey> = run.knownAlive().filter { it !in run.after.rowsByKey }.toSet()

    /** Without the rows that the engine would park: a parent is missing, or the rubric no longer has the criterion. */
    private fun placeable(rows: List<SyncItem>, storedRubrics: List<StoredRubric> = emptyList()): List<SyncItem> {
        val leaves = storedRubrics.associate { it.id to it.leafCriterionIds } +
            rows.filterIsInstance<SyncItem.Rubric>().associate { it.rubric.id to it.rubric.leafCriterionIds }
        val rubricOf = rows.filterIsInstance<SyncItem.Evaluation>().associate { it.id to it.rubricId }
        val placed = storedRubrics.map { SetupFixtures.key(SyncCollectionType.Rubrics, it.id) }.toMutableSet()
        // Parents come before their children in the order of the collections.
        return rows.sortedBy { it.key.collection.ordinal }.filter { row ->
            val hasLeaf = row !is SyncItem.CriterionGrade || row.criterionId in leaves[rubricOf[row.evaluationId]].orEmpty()
            (hasLeaf && row.parents.all { it in placed }).also { if (it) placed += row.key }
        }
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
        const val CASES = 1000
    }
}
