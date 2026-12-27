package de.felixlf.gradingscale2.entities.sync

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import de.felixlf.gradingscale2.entities.models.rubric.Rubric as RubricModel

/**
 * The synced content of one row. The `@SerialName`s are the server format (schema 1): they follow the tables, not the
 * domain models, so that renaming a model property cannot change what is stored. A field added after the first release
 * that syncs needs a default, or rows written before it stop decoding.
 *
 * No variant checks its values: the database can hold ones the server must not get, and [SyncRowEncoder] has to
 * report them instead of throwing.
 *
 * `sortKey` is the place in lists, the same on every device. `sourceShareId` is the share an item was copied from.
 *
 * [parents] are the rows the server rules require to be alive before this one is written.
 */
sealed interface SyncItem {
    val key: RowKey
    val parents: ImmutableList<RowKey>

    @Serializable
    data class GradeScale(
        @SerialName("id") val id: String,
        @SerialName("name") val name: String,
        @SerialName("totalPoints") val totalPoints: Double,
        @SerialName("sortKey") val sortKey: Long,
        @SerialName("sourceShareId") val sourceShareId: String? = null,
    ) : SyncItem {
        @Transient
        override val key: RowKey = gradeScaleKey(id)

        @Transient
        override val parents: ImmutableList<RowKey> = persistentListOf()
    }

    @Serializable
    data class Grade(
        @SerialName("id") val id: String,
        @SerialName("name") val name: String,
        @SerialName("percentage") val percentage: Double,
        @SerialName("scaleId") val scaleId: String,
        @SerialName("sortKey") val sortKey: Long,
    ) : SyncItem {
        @Transient
        override val key: RowKey = RowKey(SyncCollectionType.Grades, persistentListOf(id))

        @Transient
        override val parents: ImmutableList<RowKey> = persistentListOf(gradeScaleKey(scaleId))
    }

    /** The whole aggregate, so that sibling weights always come from one device. Has no parents: its scale may be deleted. */
    data class Rubric(
        val rubric: RubricModel,
        val sortKey: Long,
        val sourceShareId: String? = null,
    ) : SyncItem {
        override val key: RowKey = rubricKey(rubric.id)
        override val parents: ImmutableList<RowKey> = persistentListOf()
    }

    @Serializable
    data class SchoolClass(
        @SerialName("id") val id: String,
        @SerialName("name") val name: String,
        @SerialName("archived") val archived: Boolean,
        @SerialName("sortKey") val sortKey: Long,
    ) : SyncItem {
        @Transient
        override val key: RowKey = classKey(id)

        @Transient
        override val parents: ImmutableList<RowKey> = persistentListOf()
    }

    @Serializable
    data class Student(
        @SerialName("id") val id: String,
        @SerialName("name") val name: String,
        @SerialName("sortKey") val sortKey: Long,
    ) : SyncItem {
        @Transient
        override val key: RowKey = studentKey(id)

        @Transient
        override val parents: ImmutableList<RowKey> = persistentListOf()
    }

    @Serializable
    data class ClassMember(
        @SerialName("classId") val classId: String,
        @SerialName("studentId") val studentId: String,
        @SerialName("position") val position: Int,
    ) : SyncItem {
        @Transient
        override val key: RowKey = RowKey(SyncCollectionType.ClassMembers, persistentListOf(classId, studentId))

        @Transient
        override val parents: ImmutableList<RowKey> = persistentListOf(classKey(classId), studentKey(studentId))
    }

    @Serializable
    data class Evaluation(
        @SerialName("id") val id: String,
        @SerialName("rubricId") val rubricId: String,
        @SerialName("name") val name: String,
        @SerialName("classId") val classId: String,
        @SerialName("sortKey") val sortKey: Long,
    ) : SyncItem {
        @Transient
        override val key: RowKey = evaluationKey(id)

        @Transient
        override val parents: ImmutableList<RowKey> = persistentListOf(rubricKey(rubricId), classKey(classId))
    }

    @Serializable
    data class RosterRow(
        @SerialName("evaluationId") val evaluationId: String,
        @SerialName("studentId") val studentId: String,
        @SerialName("position") val position: Int,
        @SerialName("leftClass") val leftClass: Boolean,
    ) : SyncItem {
        @Transient
        override val key: RowKey = rosterRowKey(evaluationId, studentId)

        @Transient
        override val parents: ImmutableList<RowKey> = persistentListOf(evaluationKey(evaluationId), studentKey(studentId))
    }

    @Serializable
    data class CriterionGrade(
        @SerialName("evaluationId") val evaluationId: String,
        @SerialName("studentId") val studentId: String,
        @SerialName("criterionId") val criterionId: String,
        @SerialName("levelKey") val levelKey: String,
        @SerialName("exactPercent") val exactPercent: Double? = null,
    ) : SyncItem {
        @Transient
        override val key: RowKey =
            RowKey(SyncCollectionType.CriterionGrades, persistentListOf(evaluationId, studentId, criterionId))

        @Transient
        override val parents: ImmutableList<RowKey> = persistentListOf(
            rosterRowKey(evaluationId, studentId),
            evaluationKey(evaluationId),
            studentKey(studentId),
        )
    }
}

private fun gradeScaleKey(id: String) = RowKey(SyncCollectionType.GradeScales, persistentListOf(id))

private fun rubricKey(id: String) = RowKey(SyncCollectionType.Rubrics, persistentListOf(id))

private fun classKey(id: String) = RowKey(SyncCollectionType.Classes, persistentListOf(id))

private fun studentKey(id: String) = RowKey(SyncCollectionType.Students, persistentListOf(id))

private fun evaluationKey(id: String) = RowKey(SyncCollectionType.Evaluations, persistentListOf(id))

private fun rosterRowKey(evaluationId: String, studentId: String) =
    RowKey(SyncCollectionType.RosterRows, persistentListOf(evaluationId, studentId))
