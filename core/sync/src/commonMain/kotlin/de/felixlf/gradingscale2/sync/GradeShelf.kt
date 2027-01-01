package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.NewNotice
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/** Sets grades aside with the names of now, for one page. The only place that does: a grade without a notice is on no list. */
internal class GradeShelf(private val transaction: SyncTransaction) {
    /** May outlive a refusal: what was refused is tried again only by the next page, which has a shelf of its own. */
    private val putInThisPage = mutableSetOf<RowKey>()
    private val namesOfRubric = mutableMapOf<RowKey, List<LostGradeNames>>()

    /**
     * Of one cell the first grade counts, which is that of this device: the server's version of it is looked at later. One of
     * an earlier pull is replaced. Evaluations and pupils of [grades] have to be stored. [deviceId] wrote the row that caused it.
     */
    suspend fun put(rubricKey: RowKey, grades: List<SyncItem.CriterionGrade>, deviceId: String) {
        val newGrades = grades.filter { putInThisPage.add(it.key) }
        if (newGrades.isEmpty()) return
        rememberNames(rubricKey)
        newGrades.forEach { transaction.setAsideGrades.put(nameGrade(it, rubricKey, namesOfRubric.getValue(rubricKey))) }
        // After the grades, and for each of them again: with a new id an OK or a deletion for the old list does nothing
        transaction.notices.put(NewNotice.GradesSetAside(rubricKey), deviceId)
    }

    /**
     * For a grade that arrives after its criterion has gone here: under the rubric that has the criterion, or had it before
     * this page. The evaluation can have another one by now, which never had it; that one counts only if nobody here knows the
     * criterion. The evaluation and the pupil of [grade] have to be stored.
     */
    suspend fun putLate(grade: SyncItem.CriterionGrade, deviceId: String) {
        val rubricKey = transaction.relations.rubricWith(grade.criterionId)
            ?: namesOfRubric.entries.firstOrNull { (_, versions) -> versions.any { it.knows(grade) } }?.key
            ?: transaction.localRows.rubricKeyOf(grade)
        put(checkNotNull(rubricKey) { "The evaluation is not stored" }, listOf(grade), deviceId)
    }

    /**
     * Call it before a rubric that loses criteria is written, and before an evaluation gets another one: another version of a
     * grade on them can come later in the page, when the old rubric may be gone.
     */
    suspend fun rememberNames(rubricKey: RowKey) {
        if (rubricKey !in namesOfRubric) namesOfRubric[rubricKey] = rubricVersions(rubricKey)
    }

    /** As it is stored, and as the server was last known to have it: the teacher can have removed the criterion here. */
    private suspend fun rubricVersions(rubricKey: RowKey): List<LostGradeNames> {
        val base = transaction.knownRows.find(rubricKey)?.base?.let { SyncBase.read(rubricKey, it).getOrNull() }
        return listOfNotNull(read(rubricKey), base).filterIsInstance<SyncItem.Rubric>().map { version ->
            LostGradeNames(version.rubric, scale = transaction.localRows.gradeScale(version.rubric.gradeScaleId).getOrNull())
        }
    }

    private suspend fun nameGrade(grade: SyncItem.CriterionGrade, rubricKey: RowKey, versions: List<LostGradeNames>): SetAsideGrade {
        val names = versions.firstOrNull { it.knows(grade) } ?: versions.firstOrNull() ?: LostGradeNames(rubric = null, scale = null)
        val parents = grade.parents.map { read(it) }
        return names.nameGrade(
            grade = grade,
            rubricId = rubricKey.components.first(),
            evaluationName = parents.filterIsInstance<SyncItem.Evaluation>().first().name,
            studentName = parents.filterIsInstance<SyncItem.Student>().first().name,
        )
    }

    private suspend fun read(key: RowKey): SyncItem? = (transaction.localRows.read(key) as? LocalRow.Present)?.item
}
