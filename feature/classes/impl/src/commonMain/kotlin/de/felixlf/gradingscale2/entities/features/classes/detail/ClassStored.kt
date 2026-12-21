package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.usecases.classes.ClassDetails
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import kotlinx.collections.immutable.ImmutableList

/** What the database holds for the loaded id; every variant carries its id so a previous class never shows. */
internal sealed interface ClassStored {
    data object Loading : ClassStored

    data class Missing(val classId: String) : ClassStored

    data class Found(
        val classId: String,
        val details: ClassDetails,
        val students: ImmutableList<StudentWithClasses>,
        val classes: ImmutableList<ClassSummary>,
    ) : ClassStored

    /** The id this value belongs to; null while loading. */
    fun classIdOrNull(): String? = when (this) {
        Loading -> null
        is Found -> classId
        is Missing -> classId
    }
}
