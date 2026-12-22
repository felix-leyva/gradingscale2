package de.felixlf.gradingscale2.entities.daos.rubric

/**
 * One class ⟕ membership row; studentId is null for a class without members. SQLDelight fills it through its constructor,
 * by position: the parameters must stay in the order of the selected columns of the ...WithMembers queries.
 */
internal data class ClassMemberRow(
    val classId: String,
    val className: String,
    val archived: Long,
    val studentId: String?,
)
