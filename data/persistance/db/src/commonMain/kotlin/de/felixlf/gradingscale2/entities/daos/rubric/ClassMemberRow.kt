package de.felixlf.gradingscale2.entities.daos.rubric

/** Backend-neutral shape of one class ⟕ membership row; studentId is null for a class without members. */
internal data class ClassMemberRow(
    val classId: String,
    val className: String,
    val archived: Long,
    val studentId: String?,
)
