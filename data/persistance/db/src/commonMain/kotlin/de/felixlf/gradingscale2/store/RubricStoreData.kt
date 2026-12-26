package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Serializable snapshot of all rubric-related entities persisted in KStore for web targets.
 *
 * After a decode failure the app starts empty and only a backup copy is left (the codec runs with clearOnError), so the
 * pre-classes JSON must decode into this shape: every field has a default. [schemaVersion] is informational only (for
 * debugging and future formats): old JSON without the key also decodes as [CURRENT_VERSION], so nothing may branch on
 * it. RubricStoreMigration decides by data shape instead.
 *
 * [damagedRubrics] are the stored rubrics that cannot be read, see [DamagedItemsSerializer].
 */
@OptIn(ExperimentalSerializationApi::class)
@KeepGeneratedSerializer
@Serializable(with = RubricStoreDataSerializer::class)
internal data class RubricStoreData(
    val schemaVersion: Int = CURRENT_VERSION,
    @Serializable(with = PersistentListSerializer::class)
    val rubrics: PersistentList<Rubric> = persistentListOf(),
    @Serializable(with = PersistentListSerializer::class)
    val evaluations: PersistentList<StoredEvaluation> = persistentListOf(),
    @Serializable(with = PersistentListSerializer::class)
    val criterionGrades: PersistentList<CriterionGrade> = persistentListOf(),
    @Serializable(with = PersistentListSerializer::class)
    val students: PersistentList<Student> = persistentListOf(),
    @Serializable(with = PersistentListSerializer::class)
    val classes: PersistentList<SchoolClass> = persistentListOf(),
    @Serializable(with = PersistentListSerializer::class)
    val damagedRubrics: PersistentList<JsonElement> = persistentListOf(),
) {
    companion object {
        const val CURRENT_VERSION = 2
    }
}
