package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.at
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.random.Random

/**
 * Two sides which grew out of one stock, each changed on its own: the same keys with equal and with other content, rows
 * only on one side, rows the account deleted or this app cannot read, damaged rubrics, stale grades and imports made
 * twice, and the preinstalled example, on each side in some language, changed or not, used or not. References hold on each side,
 * as in a database.
 *
 * Every row stands in a place of its own on each side, and the account can have grades left behind below a scale that it
 * deleted or never had.
 *
 * Not generated: levels of a deleted scale and rows whose key cannot be named (the tests of the rules have them), and an
 * scale of the account which a damaged rubric here uses and which cannot even be decoded. The latter stays under its key and
 * meets the account's grades: the known limit in `core/sync/AGENTS.md`.
 */
internal class RandomSignIn(seed: Int) {
    private val random = Random(seed)

    /** Of its own, so that these draws change nothing else in the case of a seed. */
    private val places = Random(seed.inv())

    /** As [places], for what is done to a side once it is complete. */
    private val afterwards = Random(seed + 1_000_000)
    private val scales: List<List<SyncItem>> =
        listOf(SetupFixtures.builtIn(), SetupFixtures.builtIn(SetupFixtures.OTHER_BUILT_IN)) +
            (1..random.nextInt(0, 3)).map { n -> newScale("s$n") }
    private val rubrics: List<SyncItem.Rubric> = (1..random.nextInt(0, 4)).map { newRubric("r$it") } +
        if (chance(60)) listOf(ExampleFixtures.german()) else emptyList()
    private val classes = (1..2).map { SetupFixtures.schoolClass("k$it") }
    private val students = (1..3).map { SetupFixtures.student("p$it") }
    private val evaluations: List<List<SyncItem>> =
        if (rubrics.isEmpty()) emptyList() else (1..random.nextInt(0, 4)).map { newEvaluation("e$it", rubrics.random(random)) }

    val local: RandomSide = localSide()
    val account: RandomSide = accountSide()

    private fun chance(percent: Int) = random.nextInt(100) < percent

    private fun newScale(id: String) =
        SetupFixtures.scale(id, SetupFixtures.g("A", 0.8), SetupFixtures.g("B", 0.4), SetupFixtures.g("C", 0.0), name = "Scale $id")

    private fun newRubric(id: String): SyncItem.Rubric {
        val scale = scales.random(random)
        val levels = if (chance(30)) listOf(CustomLevel("$id-high", "High", 0.5), CustomLevel("$id-low", "Low", 0.0)) else null
        val criteria = listOf(
            Criterion(
                "$id-main",
                "Main $id",
                0.5,
                persistentListOf(Criterion("$id-one", "One $id", 0.5), Criterion("$id-two", "Two $id", 0.5)),
            ),
            SetupFixtures.criterion("$id-other", "Other $id"),
        )
        val scaleId = (scale.first() as SyncItem.GradeScale).id
        val levelKeys = levels?.map { it.id } ?: scale.filterIsInstance<SyncItem.Grade>().map { it.id }
        val texts = listOf("$id-one", "$id-other").filter { chance(60) }.map { SetupFixtures.text(id, it, levelKeys.random(random)) }
        return SetupFixtures.rubric(
            id,
            scaleId,
            criteria = criteria,
            descriptors = texts,
            levels = levels,
            share = if (chance(40)) "share-$id" else null,
        )
    }

    private fun levelKeys(rubric: SyncItem.Rubric): List<String> = when (val mode = rubric.rubric.levelMode) {
        is LevelMode.Custom -> mode.levels.map { it.id }
        LevelMode.OnePerGrade -> scales.first { (it.first() as SyncItem.GradeScale).id == rubric.rubric.gradeScaleId }
            .filterIsInstance<SyncItem.Grade>().map { it.id }
    }

    private fun newEvaluation(id: String, rubric: SyncItem.Rubric): List<SyncItem> {
        val classId = classes.random(random).id
        val graded = students.filter { chance(70) }
        val cells = graded.flatMap { pupil ->
            rubric.rubric.leafCriterionIds.filter { chance(60) }.map { criterion ->
                SetupFixtures.cell(id, pupil.id, criterion, levelKeys(rubric).random(random), if (chance(20)) 0.25 else null)
            }
        }
        return listOf(SetupFixtures.evaluation(id, rubric.rubric.id, classId)) + graded.map { SetupFixtures.roster(id, it.id) } + cells
    }

    private fun changedScale(rows: List<SyncItem>): List<SyncItem> {
        val scale = rows.first() as SyncItem.GradeScale
        val grades = rows.drop(1).filterIsInstance<SyncItem.Grade>()
        return when (random.nextInt(4)) {
            0 -> listOf(scale.copy(name = "${scale.name}, renamed")) + grades
            1 -> listOf(scale) + grades.dropLast(1)
            2 -> listOf(scale) + grades + SyncItem.Grade("${scale.id}-extra${random.nextInt(2)}", "X", 0.2, scale.id, 9)
            else -> listOf(scale) + grades.map { if (it == grades.first()) it.copy(percentage = 0.95) else it }
        }
    }

    private fun changedRubric(rubric: SyncItem.Rubric): SyncItem.Rubric = when (random.nextInt(3)) {
        0 -> rubric.copy(rubric = rubric.rubric.copy(name = "${rubric.rubric.name}, renamed"))
        1 -> rubric.copy(rubric = rubric.rubric.copy(subject = "Subject ${random.nextInt(3)}"))
        else -> rubric.copy(
            rubric = rubric.rubric.copy(descriptors = rubric.rubric.descriptors.map { it.copy(text = "${it.text}!") }.toPersistentList()),
        )
    }

    /**
     * The rubric of one side: it may stand in another place of the list. The example always may, because each device was
     * installed at another time, and maybe in another language.
     */
    private fun installed(rubric: SyncItem.Rubric): SyncItem.Rubric {
        if (rubric.key != ExampleFixtures.key) return rubric.copy(sortKey = places.nextLong(3))
        val sortKey = random.nextLong(3)
        return if (chance(50)) ExampleFixtures.german(sortKey) else ExampleFixtures.english(sortKey)
    }

    private fun changedOrNot(rubric: SyncItem.Rubric): SyncItem.Rubric = when {
        !chance(25) -> rubric
        rubric.key == ExampleFixtures.key && chance(30) -> rubric.copy(
            rubric = rubric.rubric.copy(gradeScaleId = (scales.random(random).first() as SyncItem.GradeScale).id),
        )
        else -> changedRubric(rubric)
    }

    private fun changedEvaluation(rows: List<SyncItem>, present: List<SyncItem.Rubric>, keepsStale: Boolean): List<SyncItem> {
        val evaluation = rows.first() as SyncItem.Evaluation
        val rubric = present.first { it.rubric.id == evaluation.rubricId }
        val rest = rows.drop(1)
        val cells = rest.filterIsInstance<SyncItem.CriterionGrade>()
        if (chance(30) && present.size > 1) {
            val other = present.first { it != rubric }
            val moved = newEvaluation(evaluation.id, other)
            val stale = if (keepsStale) cells else emptyList()
            val roster = (moved + rows).filterIsInstance<SyncItem.RosterRow>().distinctBy { it.key }
            return listOf(evaluation.copy(rubricId = other.rubric.id)) + roster +
                (moved.filterIsInstance<SyncItem.CriterionGrade>() + stale).distinctBy { it.key }
        }
        val changed = cells.map { if (chance(50)) it.copy(levelKey = levelKeys(rubric).random(random)) else it }
        return listOf(rows.first()) + rest.filterNot { it is SyncItem.CriterionGrade } + changed.filterNot { chance(20) }
    }

    private fun localSide(): RandomSide {
        val keptRubrics = rubrics.filterNot { chance(10) }.map { changedOrNot(installed(it)) }
        val keptScales = keptScales(keptRubrics, dropped = 8)
        val twinScales = scales.drop(2).filter { chance(20) }.map { rows -> renamedScale(rows) }
        val damagedIds = keptRubrics.filter { chance(8) }.map { it.rubric.id }.toSet()
        val pupils = students.filterNot { chance(5) }
        val keptEvaluations = evaluationsOn(keptRubrics, pupils) { changedEvaluation(it, keptRubrics, keepsStale = true) }
        val rows = (keptScales + twinScales).flatten() + keptRubrics.filterNot {
            it.rubric.id in damagedIds
        } + classes + pupils + classes.flatMap { school -> pupils.filter { chance(50) }.map { SetupFixtures.member(school.id, it.id) } } +
            keptEvaluations.flatten()
        val damaged = keptRubrics.filter { it.rubric.id in damagedIds }.map { SetupFixtures.storedRubricOf(it) }
        return RandomSide(placed(rows), damaged)
    }

    private fun accountSide(): RandomSide {
        if (chance(7)) return RandomSide(emptyList())
        // Imported on each device for itself: the account has it under other ids only.
        val importedElsewhere = rubrics.filter { it.sourceShareId != null && chance(50) }
        val keptRubrics = (rubrics - importedElsewhere.toSet()).filterNot { chance(20) }
            .map { changedOrNot(installed(it)) }
        val used = (keptRubrics + importedElsewhere).map { it.rubric.gradeScaleId }.toSet()
        val madeElsewhere = scales.drop(2).filter { (it.first() as SyncItem.GradeScale).id !in used && chance(50) }
        val keptScales = keptScales(keptRubrics + importedElsewhere, dropped = 15) - madeElsewhere.toSet()
        val pupils = students.filterNot { chance(5) }
        val keptEvaluations = evaluationsOn(keptRubrics, pupils) { changedEvaluation(it, keptRubrics, keepsStale = false) }
        val rows = keptScales.flatten() + keptRubrics + classes + pupils +
            classes.flatMap { school -> pupils.filter { chance(50) }.map { SetupFixtures.member(school.id, it.id) } } +
            keptEvaluations.flatten()
        val present = rows.map { it.key }.toSet()
        val elsewhere = (importedElsewhere + madeElsewhere.flatten()).map { it.key }.toSet()
        val everything = (scales.flatten() + rubrics + students + evaluations.flatten()).map { it.key }
        val twins = madeElsewhere.flatMap { renamedScale(it) } + importedElsewhere.map { twin(it) }
        val deleted = everything.filter { it !in present && it !in elsewhere && chance(60) }
        val pinned = pinnedScalesIn(rows)
        val unreadable = unreadableKeys(rows + twins) - pinned
        val malformed = unreadable.filter { chance(40) }.toSet()
        val newer = unreadable - malformed + pinned.filter { chance(40) }
        val leftBehind = gradesLeftBehind(rows, deleted.toSet())
        return RandomSide(placed(rows + twins + leftBehind), deleted = deleted, newer = newer, malformed = malformed)
    }

    /** The rubrics have got their place in [installed]. */
    private fun placed(rows: List<SyncItem>): List<SyncItem> =
        rows.map { if (it is SyncItem.Rubric) it else it.at(afterwards.nextLong(3)) }

    /**
     * Grades with another percentage below a scale of which the account has no row in [rows], as another device can leave
     * them. Not below one that a damaged rubric here uses: it cannot move, the known limit.
     */
    private fun gradesLeftBehind(rows: List<SyncItem>, deleted: Set<RowKey>): List<SyncItem> {
        val present = rows.filterIsInstance<SyncItem.GradeScale>().map { it.id } + local.damaged.map { it.gradeScaleId }
        return scales.filterNot { (it.first() as SyncItem.GradeScale).id in present }
            .flatten()
            .filterIsInstance<SyncItem.Grade>()
            .filter { it.key !in deleted && afterwards.nextInt(100) < 90 }
            .map { it.copy(percentage = 0.7) }
    }

    /** Most accounts can be read as a whole. */
    private fun unreadableKeys(rows: List<SyncItem>): Set<RowKey> {
        if (!chance(30)) return emptySet()
        return rows.map { it.key }.filter { chance(12) }.toSet()
    }

    /** The headers among [rows] of the scales which a damaged rubric here uses. */
    private fun pinnedScalesIn(rows: List<SyncItem>): Set<RowKey> {
        val pinned = local.damaged.map { SetupFixtures.key(SyncCollectionType.GradeScales, it.gradeScaleId) }.toSet()
        return rows.map { it.key }.filter { it in pinned }.toSet()
    }

    /** A scale in use is not dropped: the app would copy its levels into the rubric first. */
    private fun keptScales(used: List<SyncItem.Rubric>, dropped: Int): List<List<SyncItem>> {
        val usedIds = used.map { it.rubric.gradeScaleId }.toSet()
        return scales
            .filter { (it.first() as SyncItem.GradeScale).id in usedIds || !chance(dropped) }
            .map { if (chance(25)) changedScale(it) else it }
    }

    /** The evaluations of a side whose rubric it has, with the pupils it has. */
    private fun evaluationsOn(
        present: List<SyncItem.Rubric>,
        pupils: List<SyncItem.Student>,
        change: (List<SyncItem>) -> List<SyncItem>,
    ): List<List<SyncItem>> {
        val pupilIds = pupils.map { it.id }.toSet()
        return evaluations
            .filter { rows -> present.any { it.rubric.id == (rows.first() as SyncItem.Evaluation).rubricId } && !chance(12) }
            .filterNot { rows -> (rows.first() as SyncItem.Evaluation).rubricId == ExampleFixtures.ID && chance(60) }
            .map { if (chance(40)) change(it) else it }
            .map { rows -> rows.filter { row -> pupilOf(row)?.let { it in pupilIds } != false } }
    }

    private fun pupilOf(row: SyncItem): String? = when (row) {
        is SyncItem.RosterRow -> row.studentId
        is SyncItem.CriterionGrade -> row.studentId
        else -> null
    }

    private fun renamedScale(rows: List<SyncItem>): List<SyncItem> {
        val scale = rows.first() as SyncItem.GradeScale
        val id = "${scale.id}-twin"
        return listOf(scale.copy(id = id)) +
            rows.drop(1).filterIsInstance<SyncItem.Grade>().map { it.copy(id = "${it.id}-twin", scaleId = id) }
    }

    /** "Import again": the same content under new ids. */
    private fun twin(item: SyncItem.Rubric): SyncItem.Rubric {
        val criterionIds = item.rubric.allCriteria.associate { it.id to "${it.id}-twin" }
        val levelIds = item.rubric.ownLevels.associate { it.id to "${it.id}-twin" }
        return item.copy(rubric = item.rubric.renamed("${item.rubric.id}-twin", criterionIds, levelIds))
    }
}
