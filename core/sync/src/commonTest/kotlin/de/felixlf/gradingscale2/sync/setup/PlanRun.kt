package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A plan, carried out on the rows of [before] as the database would: every write must find what it refers to, nothing in
 * use may be removed, and no write may take a grade along that the plan does not name.
 */
internal class PlanRun(val before: LocalContent, val account: AccountContent, val steps: List<CombineStep>) {
    /** It may be replaced by the account's, whose scale the account may not have either, or not readable. */
    private val replacedExample = ExampleFixtures.ID.takeIf { ExampleFixtures.content.hasUntouchedExample(before) }
    private val rows = before.rows.associateBy { it.key }.toMutableMap<RowKey, SyncItem>()
    private val rubrics = before.storedRubrics.associateBy { it.id }.toMutableMap()

    val written = steps.filterIsInstance<CombineStep.Write>().map { it.item }
    val removed = steps.filterIsInstance<CombineStep.Remove>().map { it.key }
    val known: List<KnownRow> = steps.filterIsInstance<CombineStep.Know>().map { it.row }

    init {
        steps.forEach { step ->
            when (step) {
                is CombineStep.Write -> write(step.item)
                is CombineStep.Remove -> remove(step.key)
                is CombineStep.Know -> Unit
            }
        }
    }

    val after: LocalContent = LocalContent(rows.values.toList().toImmutableList(), rubrics.values.toList().toImmutableList())

    fun row(key: RowKey): SyncItem? = rows[key]

    inline fun <reified T : SyncItem> all(): List<T> = after.rows.filterIsInstance<T>()

    fun knownAlive(): Set<RowKey> = known.filterNot { it.isDeleted }.map { it.key }.toSet()

    fun knownDeleted(): Set<RowKey> = known.filter { it.isDeleted }.map { it.key }.toSet()

    private fun write(item: SyncItem) {
        when (item) {
            is SyncItem.Grade -> assertStored(SyncCollectionType.GradeScales, item.scaleId, item)
            is SyncItem.Rubric -> rubrics[item.rubric.id] = SetupFixtures.storedRubricOf(item).also { new ->
                val lost = gradesOfRubric(item.rubric.id).filterNot { it.criterionId in new.leafCriterionIds }
                val alreadyStale = lost.filterNot { it.criterionId in rubrics[item.rubric.id]?.leafCriterionIds.orEmpty() }
                assertTrue((lost - alreadyStale.toSet()).isEmpty(), "Writing $item deletes grades")
            }
            is SyncItem.Evaluation -> {
                assertTrue(item.rubricId in rubrics, "$item before its rubric")
                assertStored(SyncCollectionType.Classes, item.classId, item)
                deleteGradesOnOtherRubrics(item)
            }
            is SyncItem.RosterRow -> {
                assertStored(SyncCollectionType.Evaluations, item.evaluationId, item)
                assertStored(SyncCollectionType.Students, item.studentId, item)
            }
            is SyncItem.CriterionGrade -> assertValidTarget(item)
            is SyncItem.ClassMember, is SyncItem.GradeScale, is SyncItem.SchoolClass, is SyncItem.Student -> Unit
        }
        rows[item.key] = item
    }

    /** What the database does to an evaluation that gets another rubric. The plan has to say it for each grade. */
    private fun deleteGradesOnOtherRubrics(evaluation: SyncItem.Evaluation) {
        val stored = rows[evaluation.key] as SyncItem.Evaluation? ?: return
        if (stored.rubricId == evaluation.rubricId) return
        val leaves = rubrics.getValue(evaluation.rubricId).leafCriterionIds
        val lost = rows.values.filterIsInstance<SyncItem.CriterionGrade>()
            .filter { it.evaluationId == evaluation.id && it.criterionId !in leaves }
            .map { it.key }
            .toSet()
        val named = removed.toSet() + written.map { it.key }
        assertTrue(named.containsAll(lost), "Writing $evaluation deletes grades that the plan does not name: ${lost - named}")
        rows -= lost
    }

    private fun assertValidTarget(grade: SyncItem.CriterionGrade) {
        val evaluation = rows[SetupFixtures.key(SyncCollectionType.Evaluations, grade.evaluationId)] as SyncItem.Evaluation?
        val leaves = evaluation?.let { rubrics[it.rubricId]?.leafCriterionIds }.orEmpty()
        assertTrue(grade.criterionId in leaves, "$grade has no leaf criterion")
        val rosterKey = SetupFixtures.key(SyncCollectionType.RosterRows, grade.evaluationId, grade.studentId)
        assertTrue(rosterKey in rows, "$grade before its roster row")
    }

    private fun assertStored(collection: SyncCollectionType, id: String, by: SyncItem) =
        assertTrue(SetupFixtures.key(collection, id) in rows, "$by before $collection $id")

    private fun gradesOfRubric(rubricId: String): List<SyncItem.CriterionGrade> {
        val evaluations = rows.values.filterIsInstance<SyncItem.Evaluation>().filter { it.rubricId == rubricId }.map { it.id }
        return rows.values.filterIsInstance<SyncItem.CriterionGrade>().filter { it.evaluationId in evaluations }
    }

    private fun remove(key: RowKey) {
        val id = key.components.first()
        val user = when (key.collection) {
            SyncCollectionType.GradeScales -> rows.values.firstOrNull { it is SyncItem.Grade && it.scaleId == id }
                ?: rubrics.values.firstOrNull { it.gradeScaleId == id && it.id != replacedExample }
            SyncCollectionType.Rubrics -> rows.values.firstOrNull { it is SyncItem.Evaluation && it.rubricId == id }
            SyncCollectionType.Evaluations -> rows.values.firstOrNull {
                (it is SyncItem.RosterRow && it.evaluationId == id) || (it is SyncItem.CriterionGrade && it.evaluationId == id)
            }
            SyncCollectionType.RosterRows -> rows.values.firstOrNull {
                it is SyncItem.CriterionGrade && it.evaluationId == id && it.studentId == key.components[1]
            }
            else -> null
        }
        assertNull(user, "$key is in use")
        if (key.collection == SyncCollectionType.Rubrics) rubrics.remove(id)
        rows.remove(key)
    }

    companion object {
        fun of(local: LocalContent, account: AccountContent, newId: () -> String = SetupFixtures.newIds()) =
            PlanRun(local, account, CombinePlanner.plan(local, account, ExampleFixtures.content, newId))
    }
}
