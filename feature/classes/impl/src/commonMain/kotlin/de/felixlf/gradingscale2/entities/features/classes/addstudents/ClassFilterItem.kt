package de.felixlf.gradingscale2.entities.features.classes.addstudents

/** [classId] null = "All classes"; [count] = its students not in the open class (desktop list, canvas). */
internal data class ClassFilterItem(
    val classId: String?,
    val name: String,
    val isArchived: Boolean,
    val count: Int,
    val isSelected: Boolean,
) {
    val isAllClasses: Boolean = classId == null
    val isNameMissing: Boolean = classId != null && name.isBlank()
}
