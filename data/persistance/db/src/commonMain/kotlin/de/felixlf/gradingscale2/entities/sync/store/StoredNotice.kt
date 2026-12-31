package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

/** Everything that a [SyncNotice] is made of, comparable, because that type is not. toString() leaves out the names. */
internal data class StoredNotice(
    val id: Long,
    val subject: RowKey,
    val body: NoticeBody,
    val isSeen: Boolean,
    val device: AccountDevice?,
    /** Of a rubric; null if it is gone or damaged. The body keeps the name of then, by which nobody finds a renamed one. */
    val rubricNameNow: String?,
    /** Of [NoticeBody.GradesSetAside]. */
    val grades: ImmutableList<SetAsideGradeBody>,
    /** Of [NoticeBody.DeletedElsewhere], as the next one. */
    val lostGrades: Int,
    val otherLostChanges: Int,
    /** Of [NoticeBody.LevelsGone]. */
    val gradesWithoutLevel: Int,
    /** Of [NoticeBody.ScaleGone]; null if it has nothing to tell now. */
    val isScaleLocked: Boolean?,
    /** Of [NoticeBody.RubricIsBack]: that of the first evaluation with the rubric; null if there is none. */
    val evaluationName: String?,
) {
    override fun toString() = "StoredNotice($id, ${body.kind})"

    fun toSyncNotice(): SyncNotice = when (body) {
        is NoticeBody.DeletedElsewhere -> SyncNotice.DeletedElsewhere(
            id = id,
            subject = subject,
            device = device,
            name = body.name,
            evaluationName = body.evaluationName,
            lostGrades = lostGrades,
            otherLostChanges = otherLostChanges,
        )
        is NoticeBody.GradesSetAside -> SyncNotice.GradesSetAside(
            id = id,
            subject = subject,
            device = device,
            rubricName = rubricNameNow ?: grades.firstNotNullOfOrNull { it.rubricName },
            grades = grades.map { it.toSetAsideGrade() }.toImmutableList(),
            isSeen = isSeen,
        )
        is NoticeBody.ClassIsBack -> SyncNotice.ClassIsBack(
            id = id,
            subject = subject,
            device = device,
            className = body.className,
            evaluationName = body.evaluationName,
            wasDeletedHere = body.wasDeletedHere,
        )
        is NoticeBody.RubricCombined -> SyncNotice.RubricCombined(
            id = id,
            subject = subject,
            device = device,
            rubricName = rubricNameNow ?: body.rubricName,
            taken = body.taken.toImmutableSet(),
            overruled = body.overruled.toImmutableSet(),
        )
        is NoticeBody.LevelsGone -> SyncNotice.LevelsGone(
            id = id,
            subject = subject,
            device = device,
            rubricName = rubricNameNow ?: body.rubricName,
            gradeCount = gradesWithoutLevel,
        )
        is NoticeBody.ScaleGone -> SyncNotice.ScaleGone(
            id = id,
            subject = subject,
            device = device,
            rubricName = rubricNameNow ?: body.rubricName,
            isScaleLocked = isScaleLocked == true,
        )
        is NoticeBody.RubricIsBack -> SyncNotice.RubricIsBack(
            id = id,
            subject = subject,
            device = device,
            rubricName = rubricNameNow ?: body.rubricName,
            evaluationName = evaluationName.orEmpty(),
            deleted = body.deleted,
        )
    }
}
