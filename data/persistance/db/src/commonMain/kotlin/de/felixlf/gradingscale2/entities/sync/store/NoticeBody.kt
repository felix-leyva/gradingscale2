package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.rubric.RubricPart
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * `sync_notice.body`: what cannot be looked up later. Only this device reads it; a field added later needs a default.
 * toString() leaves out the names.
 */
@Serializable
internal sealed interface NoticeBody {
    val kind: NoticeKind

    @Serializable
    @SerialName("deletedElsewhere")
    data class DeletedElsewhere(
        @SerialName("name") val name: String?,
        @SerialName("evaluationName") val evaluationName: String?,
    ) : NoticeBody {
        @Transient
        override val kind = NoticeKind.DELETED_ELSEWHERE

        override fun toString() = kind.name
    }

    @Serializable
    @SerialName("gradesSetAside")
    data object GradesSetAside : NoticeBody {
        @Transient
        override val kind = NoticeKind.GRADES_SET_ASIDE
    }

    @Serializable
    @SerialName("classIsBack")
    data class ClassIsBack(
        @SerialName("className") val className: String,
        @SerialName("evaluationName") val evaluationName: String,
        @SerialName("wasDeletedHere") val wasDeletedHere: Boolean,
    ) : NoticeBody {
        @Transient
        override val kind = NoticeKind.CLASS_IS_BACK

        override fun toString() = kind.name
    }

    @Serializable
    @SerialName("rubricCombined")
    data class RubricCombined(
        @SerialName("rubricName") val rubricName: String,
        @SerialName("taken") val taken: Set<RubricPart>,
        @SerialName("overruled") val overruled: Set<RubricPart>,
    ) : NoticeBody {
        @Transient
        override val kind = NoticeKind.RUBRIC_COMBINED

        /** With what an [earlier] merge did, under the name of now. */
        fun including(earlier: RubricCombined) =
            copy(taken = earlier.taken + taken, overruled = earlier.overruled + overruled)

        override fun toString() = kind.name
    }

    @Serializable
    @SerialName("levelsGone")
    data class LevelsGone(
        @SerialName("rubricName") val rubricName: String,
        @SerialName("levelKeys") val levelKeys: Set<String>,
    ) : NoticeBody {
        @Transient
        override val kind = NoticeKind.LEVELS_GONE

        override fun toString() = kind.name
    }

    @Serializable
    @SerialName("scaleGone")
    data class ScaleGone(
        @SerialName("rubricName") val rubricName: String,
        @SerialName("gradeScaleId") val gradeScaleId: String,
    ) : NoticeBody {
        @Transient
        override val kind = NoticeKind.SCALE_GONE

        override fun toString() = kind.name
    }

    @Serializable
    @SerialName("rubricIsBack")
    data class RubricIsBack(
        @SerialName("rubricName") val rubricName: String,
        @SerialName("deleted") val deleted: DeletedWhere,
    ) : NoticeBody {
        @Transient
        override val kind = NoticeKind.RUBRIC_IS_BACK

        override fun toString() = kind.name
    }

    companion object {
        fun of(notice: NewNotice): NoticeBody = when (notice) {
            is NewNotice.DeletedElsewhere -> DeletedElsewhere(notice.name, notice.evaluationName)
            is NewNotice.GradesSetAside -> GradesSetAside
            is NewNotice.ClassIsBack -> ClassIsBack(notice.className, notice.evaluationName, notice.wasDeletedHere)
            is NewNotice.RubricCombined -> RubricCombined(notice.rubricName, notice.taken, notice.overruled)
            is NewNotice.LevelsGone -> LevelsGone(notice.rubricName, notice.levelKeys)
            is NewNotice.ScaleGone -> ScaleGone(notice.rubricName, notice.gradeScaleId)
            is NewNotice.RubricIsBack -> RubricIsBack(notice.rubricName, notice.deleted)
        }
    }
}
