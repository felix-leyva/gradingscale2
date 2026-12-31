package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.StoredRubric
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.at
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What has to hold whatever is on the two sides. Seeded, so that a failure names the case which shows it. */
class CombinePlannerPropertyTest {
    private val builtInIds = setOf(SetupFixtures.BUILT_IN, SetupFixtures.OTHER_BUILT_IN)
    private val example = ExampleFixtures.key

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
        val placed = SyncCollectionType.entries.minus(SyncCollectionType.CriterionGrades).associateWith { 0 }.toMutableMap()
        var movedFromDeleted = 0
        var movedFromMissing = 0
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
            run.written.filter { it.key != example && run.before.rowsByKey[it.key]?.at(0) == it.at(0) }
                .forEach { placed[it.key.collection] = placed.getValue(it.key.collection) + 1 }
            val (fromDeleted, fromMissing) = leftBehind(signIn)
                .filter { it.scaleId !in builtInIds && it.key in run.before.rowsByKey && run.row(it.key) == null }
                .partition { scaleKey(it.scaleId) in signIn.account.deleted }
            movedFromDeleted += fromDeleted.size
            movedFromMissing += fromMissing.size
        }
        val counts = listOf(
            copies,
            rubricTwins,
            scaleTwins,
            deletions,
            revived,
            stale,
            newer,
            malformed,
            copiedBuiltIns,
            pinnedNewer,
            movedFromDeleted,
            movedFromMissing,
        )
        assertTrue(counts.all { it > 20 } && placed.values.all { it > 20 }, "$counts $placed")
    }

    /** The grades of the account whose scale it does not have. */
    private fun leftBehind(signIn: RandomSignIn): List<SyncItem.Grade> {
        val scaleIds = signIn.account.rows.filterIsInstance<SyncItem.GradeScale>().map { it.id }.toSet()
        return signIn.account.rows.filterIsInstance<SyncItem.Grade>().filterNot { it.scaleId in scaleIds }
    }

    /** As above, for the example: every way in which it is no rubric like the others. */
    @Test
    fun the_generated_cases_reach_the_rules_of_the_example() {
        var goesUp = 0
        var replaced = 0
        var gone = 0
        var deleted = 0
        var unreadable = 0
        var sameContent = 0
        var sentOver = 0
        var sentOverUsedHere = 0
        var copied = 0
        var withScale = 0
        forEachSignIn { run, signIn, _ ->
            val mine = signIn.local.rows.firstOrNull { it.key == example } ?: return@forEachSignIn
            val theirs = signIn.account.rows.firstOrNull { it.key == example } as SyncItem.Rubric?
            val after = run.row(example)
            val isKnown = example in run.knownAlive()
            if (signIn.local.hasUntouchedExample) {
                if (signIn.account.rows.isEmpty() && after == mine) goesUp++
                if (isKnown && theirs != mine) replaced++
                if (theirs == null && signIn.account.rows.isNotEmpty() && after == null) gone++
                if (example in signIn.account.deleted && after == null) deleted++
                if (theirs != null && !isKnown && after == null) unreadable++
                if (isKnown && theirs != null && scaleKey(theirs.rubric.gradeScaleId) in run.written.map { it.key }) withScale++
            } else {
                val isUsed = signIn.local.rows.any { it is SyncItem.Evaluation && it.rubricId == ExampleFixtures.ID }
                if (isKnown && after == theirs && theirs != mine) sameContent++
                if (isKnown && after != theirs) sentOver++
                if (isKnown && after != theirs && isUsed) sentOverUsedHere++
                if (theirs != null && after == null) copied++
            }
        }
        val counts = listOf(goesUp, replaced, gone, deleted, unreadable, sameContent, sentOver, sentOverUsedHere, copied, withScale)
        assertTrue(counts.all { it > 5 }, "$counts")
    }

    @Test
    fun every_reference_resolves_afterwards() = forEachSignIn { run, signIn, seed ->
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
        val hadScale = run.before.storedRubrics.filter { scaleKey(it.gradeScaleId) in wasStored }.map { it.id }.toSet() -
            // The account's version of it may be on a scale that nobody has or can read.
            (if (signIn.local.hasUntouchedExample) setOf(ExampleFixtures.ID) else emptySet())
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
     * schema of the row there. Not what is under a malformed one: the known limit. Nor an
     * untouched example, of which the other side may have another version.
     */
    @Test
    fun no_value_of_either_side_disappears() = forEachSignIn { run, signIn, seed ->
        val end = Meanings(endOfFirstSync(run, signIn))
        val server = Meanings(serverAfterFirstSync(run, signIn))
        val stale = staleKeys(signIn)
        val mine = Meanings(signIn.local.rowsOfTeacher.filterNot { it.key in stale })
        assertAllIn(end, mine, "$seed, here")
        val theirs = signIn.account.rowsOfTeacher.filterNot { it.key in signIn.account.malformed }
        assertAllIn(end, Meanings(placeable(theirs)), "$seed, account on this device")
        assertAllIn(server, Meanings(signIn.account.rowsOfTeacher), "$seed, account on the server")
    }

    /** One more, one less or another percentage would change the results of its evaluations. A damaged rubric has none. */
    @Test
    fun the_scale_of_a_rubric_here_has_the_same_grades_after_the_first_sync() = forEachSignIn { run, signIn, seed ->
        val end = endOfFirstSync(run, signIn)
        val after = if (signIn.local.hasUntouchedExample) run.after.rows.filterNot { it.key == example } else run.after.rows
        assertEquals(scalesInUse(signIn.local.rowsOfTeacher, signIn.local.rows), scalesInUse(after, end), seed)
    }

    @Test
    fun the_scale_of_a_rubric_of_the_account_has_the_same_grades_on_the_server() = forEachSignIn { run, signIn, seed ->
        val rows = signIn.account.rowsOfTeacher
        assertEquals(scalesInUse(rows, signIn.account.rows), scalesInUse(rows, serverAfterFirstSync(run, signIn)), seed)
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

    /** Of the account: the scale of rule 5 with the grades it removes, and the example that is replaced. */
    @Test
    fun only_what_is_stored_with_the_same_content_is_known_as_alive_but_for_untouched_rows() = forEachSignIn { run, signIn, seed ->
        val unstored = run.knownAlive().filter { it !in run.after.storedKeys }
        val used = signIn.account.rowsOfTeacher.filterIsInstance<SyncItem.Rubric>().map { it.rubric.gradeScaleId }.toSet()
        val untouched = signIn.account.rows.filterIsInstance<SyncItem.Grade>()
            .filter { it.scaleId in builtInIds && it.scaleId !in used }
            .map { it.key }
        assertTrue(unstored.all { it in untouched }, "$seed: $unstored")

        val theirs = signIn.account.rows.associateBy { it.key }
        val different = run.knownAlive().filter { it in run.after.rowsByKey && run.row(it) != theirs[it] }
        val scales = (builtInIds - used).map { scaleKey(it) }
        val isSentOver = signIn.account.hasUntouchedExample && !signIn.local.hasUntouchedExample
        val replaceable = scales + untouched + if (isSentOver) listOf(example) else emptyList()
        assertTrue(different.all { it in replaceable }, "$seed: $different")
    }

    /** Else this device would send its own over what another one changes before the first pull here. */
    @Test
    fun a_row_with_the_accounts_content_is_the_accounts_row_and_known() = forEachSignIn { run, _, seed ->
        val known = run.knownAlive()
        run.after.rows.forEach { row ->
            val theirs = run.account.item(row.key)
            if (row.at(0) != theirs?.at(0)) return@forEach
            assertEquals(theirs, row, seed)
            assertTrue(row.key in known, "$seed: $row")
        }
    }

    /** Else the value there would be lost once the header comes back. */
    @Test
    fun no_grade_of_the_account_below_a_missing_header_is_written_over() = forEachSignIn { run, signIn, seed ->
        leftBehind(signIn).forEach { theirs ->
            val here = run.row(theirs.key) as SyncItem.Grade? ?: return@forEach
            assertEquals(GradeContent.of(theirs), GradeContent.of(here), seed)
        }
    }

    @Test
    fun every_row_that_is_here_afterwards_and_that_the_account_deleted_is_revived() = forEachSignIn { run, signIn, seed ->
        // An untouched example goes instead, and is known as gone.
        val stored = run.after.storedKeys + if (signIn.local.hasUntouchedExample) setOf(example) else emptySet()
        assertTrue(!signIn.local.hasUntouchedExample || example !in signIn.account.deleted || run.row(example) == null, seed)
        assertEquals(signIn.account.deleted.filter { it in stored }.toSet(), run.knownDeleted(), seed)
    }

    /** Else a device that still has the evaluation could send the old rubric again, and the grades here would be lost. */
    @Test
    fun no_evaluation_that_the_account_has_or_deleted_gets_another_rubric_under_its_id() {
        var movedAway = 0
        forEachSignIn { run, signIn, seed ->
            val inAccount = signIn.account.rows.map { it.key }.toSet() + signIn.account.deleted
            signIn.local.rows.filterIsInstance<SyncItem.Evaluation>().filter { it.key in inAccount }.forEach { stored ->
                val after = run.row(stored.key) as SyncItem.Evaluation?
                assertTrue(after == null || after.rubricId in setOf(stored.rubricId, rubricOfAccount(signIn, stored)), "$seed: $stored")
                if (after == null && stored.key in signIn.account.deleted) movedAway++
            }
        }
        assertTrue(movedAway > 20, "$movedAway")
    }

    private fun rubricOfAccount(signIn: RandomSignIn, stored: SyncItem.Evaluation): String? =
        (signIn.account.rows.firstOrNull { it.key == stored.key } as SyncItem.Evaluation?)?.rubricId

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
        val unpinned = mayGoAtASecondLook(signIn, second.before)
        val removed = second.removed - unpinned
        // Nor does an unpinned one stay where it was, if a newer app wrote the account's.
        val written = second.written.filterNot {
            it.key in unpinned && it.key in signIn.account.newer && second.before.rowsByKey[it.key]?.at(0) == it.at(0)
        }
        assertTrue(written.isEmpty() && removed.isEmpty(), "$seed: $written $removed")
    }

    /**
     * What this app decodes of a newer example may look untouched: it comes again with the next pull. And the account's example
     * in the place of a damaged one may be on another scale, so that the old one is no longer pinned.
     */
    private fun mayGoAtASecondLook(signIn: RandomSignIn, again: LocalContent): Set<RowKey> {
        val unpinned = signIn.local.damaged.filter { it.id == ExampleFixtures.ID }.map { it.gradeScaleId }.toSet()
        val builtIns = ExampleFixtures.content.builtIns
        val scales = ScaleUnit.of(again.rows).filter { it.id in unpinned && builtIns.isUntouched(it) }.flatMap { it.keys }
        val isUntouched = ExampleFixtures.content.hasUntouchedExample(again)
        return (scales + listOf(example).filter { it in signIn.account.newer && isUntouched }).toSet()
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
