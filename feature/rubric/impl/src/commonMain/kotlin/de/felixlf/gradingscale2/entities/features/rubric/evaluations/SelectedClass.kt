package de.felixlf.gradingscale2.entities.features.rubric.evaluations

/**
 * The form's chosen class. [wasSeen] = it was among the offered classes at least once: a class that was just created is
 * chosen before the class list delivers it, so "not offered" alone does not mean "gone".
 */
internal data class SelectedClass(
    val classId: String? = null,
    val wasSeen: Boolean = false,
)
