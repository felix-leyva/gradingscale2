package de.felixlf.gradingscale2.entities.repositories

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass

/** The stored class before and after SchoolClassRepository.updateClass; before == after → nothing was written. */
internal data class ClassUpdate(
    val before: SchoolClass,
    val after: SchoolClass,
)
