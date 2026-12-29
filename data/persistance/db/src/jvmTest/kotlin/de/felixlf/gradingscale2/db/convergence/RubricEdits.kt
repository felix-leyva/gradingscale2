package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.toPersistentList

/** What all changes of a stored rubric have in common, as the editor of the app does it. */
internal object RubricEdits {
    /** Of a random rubric. [change] gives null if that rubric cannot be changed so. Texts of criteria that go, go too. */
    suspend fun TeacherAtDevice.editAnyRubric(change: suspend TeacherAtDevice.(Rubric) -> Rubric?): String? =
        pick("rubric")?.let { editRubric(it, change) }

    suspend fun TeacherAtDevice.editRubric(id: String, change: suspend TeacherAtDevice.(Rubric) -> Rubric?): String? {
        val changed = rubric(id)?.let { change(it) } ?: return null
        val leaves = changed.leafCriterionIds
        val clean = changed.copy(descriptors = changed.descriptors.filter { it.criterionId in leaves }.toPersistentList())
        save(LossReason.RUBRIC_CHANGED) { daos.rubricDao.upsertRubric(clean) }
        return "$id with $leaves"
    }

    /** Each text moves to one of [levelKeys]. Two texts of a criterion never share one. */
    fun Rubric.withTextsOn(levelKeys: List<String>): Rubric = copy(
        descriptors = descriptors.groupBy { it.criterionId }
            .flatMap { (_, texts) -> texts.sortedBy { it.levelKey }.zip(levelKeys) { text, level -> text.copy(levelKey = level) } }
            .toPersistentList<Descriptor>(),
    )
}
