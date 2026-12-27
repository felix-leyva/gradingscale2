package de.felixlf.gradingscale2.entities.features.shared

import kotlinx.collections.immutable.ImmutableList

/** A shared item made ready for reading. */
internal sealed interface SharedPreview {
    val name: String
    val country: String
    val city: String?
    val subject: String?
    val sharedBy: String?

    /** Server time in milliseconds. */
    val createdAt: Long

    /** Best grade first. */
    val grades: ImmutableList<SharedGradeRow>

    data class Scale(
        override val name: String,
        override val country: String,
        override val city: String?,
        override val subject: String?,
        override val sharedBy: String?,
        override val createdAt: Long,
        override val grades: ImmutableList<SharedGradeRow>,
    ) : SharedPreview

    data class Rubric(
        override val name: String,
        override val country: String,
        override val city: String?,
        override val subject: String?,
        override val sharedBy: String?,
        override val createdAt: Long,
        override val grades: ImmutableList<SharedGradeRow>,
        val scaleName: String,
        val criteria: ImmutableList<SharedCriterionRow>,
        /** Per criterion which carries grades, the text of each level. */
        val descriptors: ImmutableList<SharedDescriptorGroup>,
        val writtenDescriptors: Int,
        val possibleDescriptors: Int,
    ) : SharedPreview
}
