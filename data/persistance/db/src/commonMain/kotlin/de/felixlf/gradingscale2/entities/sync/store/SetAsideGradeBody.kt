package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * How a [SetAsideGrade] is stored in `sync_parked.body`. Only this device reads it; a field added later needs a default.
 * Comparable, but toString() leaves out the names.
 */
@Serializable
internal data class SetAsideGradeBody(
    @SerialName("grade") val grade: SyncItem.CriterionGrade,
    @SerialName("rubricId") val rubricId: String,
    @SerialName("rubricName") val rubricName: String?,
    @SerialName("evaluationName") val evaluationName: String,
    @SerialName("studentName") val studentName: String,
    @SerialName("criterionName") val criterionName: String?,
    @SerialName("levelName") val levelName: String?,
    @SerialName("percent") val percent: Double?,
    /** Without the default, bodies stored before it would be unreadable and their grades would vanish from the list. */
    @SerialName("levelText") val levelText: String? = null,
) {
    fun toSetAsideGrade() =
        SetAsideGrade(grade, rubricId, rubricName, evaluationName, studentName, criterionName, levelName, percent, levelText)

    override fun toString() = "SetAsideGradeBody(${grade.key})"

    companion object {
        fun of(setAside: SetAsideGrade) = with(setAside) {
            SetAsideGradeBody(grade, rubricId, rubricName, evaluationName, studentName, criterionName, levelName, percent, levelText)
        }
    }
}
