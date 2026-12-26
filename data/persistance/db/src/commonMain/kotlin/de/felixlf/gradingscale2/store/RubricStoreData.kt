package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

/**
 * The rubric document the released web app kept in localStorage, now only the input of [RubricStoreMigration] when that
 * data is copied into SQLite. Every field has a default, as the pre-classes documents lack several. [schemaVersion] is
 * informational only: old JSON without the key also decodes as [CURRENT_VERSION], so nothing may branch on it.
 * RubricStoreMigration decides by data shape instead.
 */
@Serializable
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
) {
    companion object {
        const val CURRENT_VERSION = 2
    }
}
