package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.sync.SyncItem

/**
 * What the rows of a side say in the teacher's words, without the ids which a combination may change: the values of the
 * grades, the texts of the rubrics and the grades of the scales.
 */
internal class Meanings(private val rows: Collection<SyncItem>) {
    /** Scales with nothing of a teacher in them: the other side may replace or remove them, but only while no rubric uses them. */
    private val untouched = BuiltInScales(SetupFixtures.shipped).let { builtIns ->
        ScaleUnit.of(rows.toList()).filter { builtIns.isUntouched(it) }.map { it.id }.toSet()
    }
    private val scales = rows.filterIsInstance<SyncItem.GradeScale>().associateBy { it.id }
    private val grades = rows.filterIsInstance<SyncItem.Grade>().associateBy { it.id }
    private val rubrics = rows.filterIsInstance<SyncItem.Rubric>().associateBy { it.rubric.id }
    private val evaluations = rows.filterIsInstance<SyncItem.Evaluation>().associateBy { it.id }

    fun cells(): Set<Meaning> = rows.filterIsInstance<SyncItem.CriterionGrade>().mapNotNull { cell ->
        val evaluation = evaluations[cell.evaluationId] ?: return@mapNotNull null
        val rubric = rubrics[evaluation.rubricId] ?: return@mapNotNull null
        val criterion = rubric.rubric.allCriteria.firstOrNull { it.id == cell.criterionId } ?: return@mapNotNull null
        val subject = "${evaluation.name} ${cell.studentId} ${criterion.name} ${cell.exactPercent}"
        Meaning(subject, cell.levelKey, level(rubric, cell.levelKey))
    }.toSet()

    fun texts(): Set<Meaning> = rubrics.values.flatMap { item ->
        item.rubric.descriptors.map { text ->
            val criterion = item.rubric.allCriteria.first { it.id == text.criterionId }
            val subject = "${item.rubric.name}/${item.rubric.subject} ${criterion.name} ${text.text}"
            Meaning(subject, text.levelKey, level(item, text.levelKey))
        }
    }.toSet()

    fun rubricNames(): Set<String> = rubrics.values.map { "${it.rubric.name}/${it.rubric.subject}" }.toSet()

    fun scaleGrades(): Set<String> = saidBy(grades.values)

    /** Those that must not disappear. */
    fun ownScaleGrades(): Set<String> = saidBy(grades.values.filter { it.scaleId !in untouched })

    private fun saidBy(grades: Collection<SyncItem.Grade>): Set<String> =
        grades.mapNotNull { grade -> scales[grade.scaleId]?.let { "${it.name}: ${grade.name} ${grade.percentage}" } }.toSet()

    private fun level(rubric: SyncItem.Rubric, key: String): String? = when (val mode = rubric.rubric.levelMode) {
        is LevelMode.Custom -> mode.levels.firstOrNull { it.id == key }?.let { "${it.name} ${it.startPercent}" }
        LevelMode.OnePerGrade -> grades[key]?.let { "${it.name} ${it.percentage}" }
    }
}
