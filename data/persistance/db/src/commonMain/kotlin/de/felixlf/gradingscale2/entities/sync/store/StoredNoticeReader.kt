package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.SelectNotices
import de.felixlf.gradingscale2.SyncNoticeQueries
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Puts the notices together with what is counted or listed elsewhere. Call it in a transaction, or the tables do not fit. */
internal class StoredNoticeReader(
    private val queries: SyncNoticeQueries,
    private val setAsideGrades: SetAsideGrades,
    private val refusedChanges: RefusedChangeReader,
    private val gradesWithoutLevel: GradesWithoutLevel,
    private val deletedScaleUse: DeletedScaleUse,
    localRows: LocalRows,
) {
    private val names = RowNames(localRows)

    suspend fun read() = StoredNotices(notices = notices(), refused = refusedChanges.read())

    /** Without the damaged ones, and without those that have nothing to tell about any more. */
    private suspend fun notices(): ImmutableList<StoredNotice> {
        val gradesByRubric = setAsideGrades.all().map(SetAsideGradeBody::of).groupBy { it.rubricId }
        val lostByCause = queries.countLostChanges(::LostChangeCount).awaitAsList().groupBy { it.cause }
        return queries.selectNotices().awaitAsList()
            .mapNotNull { row -> toNotice(row, gradesByRubric, lostByCause[row.subject].orEmpty()) }
            .filterNot { it.body is NoticeBody.GradesSetAside && it.grades.isEmpty() }
            .filterNot { it.body is NoticeBody.LevelsGone && it.gradesWithoutLevel == 0 }
            .filterNot { it.body is NoticeBody.ScaleGone && it.isScaleLocked == null }
            .filterNot { it.body is NoticeBody.RubricIsBack && it.evaluationName == null }
            .toImmutableList()
    }

    private suspend fun toNotice(
        row: SelectNotices,
        gradesByRubric: Map<String, List<SetAsideGradeBody>>,
        lostChanges: List<LostChangeCount>,
    ): StoredNotice? {
        val subject = RowKeyCodec.decode(row.subject).getOrNull() ?: return null
        val body = NoticeBodyJson.read(row.body) ?: return null
        val (lostGrades, otherChanges) = lostChanges.partition { it.collection == SyncCollectionType.CriterionGrades.wireName }
        return StoredNotice(
            id = row.id,
            subject = subject,
            body = body,
            isSeen = row.is_seen != 0L,
            device = deviceOf(row),
            rubricNameNow = if (subject.collection == SyncCollectionType.Rubrics) names.nameOf(subject) else null,
            grades = if (body is NoticeBody.GradesSetAside) gradesOf(subject, gradesByRubric) else persistentListOf(),
            lostGrades = lostGrades.sumOf { it.rowCount }.toInt(),
            otherLostChanges = otherChanges.sumOf { it.rowCount }.toInt(),
            gradesWithoutLevel = if (body is NoticeBody.LevelsGone) gradesWithoutLevel.count(subject, body.levelKeys) else 0,
            isScaleLocked = (body as? NoticeBody.ScaleGone)?.let { deletedScaleUse.isLocked(subject, it.gradeScaleId) },
            evaluationName = if (body is NoticeBody.RubricIsBack) firstEvaluationNameOf(subject) else null,
        )
    }

    private fun gradesOf(rubricKey: RowKey, gradesByRubric: Map<String, List<SetAsideGradeBody>>): ImmutableList<SetAsideGradeBody> =
        gradesByRubric[rubricKey.components.first()].orEmpty().toImmutableList()

    private suspend fun firstEvaluationNameOf(rubricKey: RowKey): String? =
        queries.selectFirstEvaluationName(rubricKey.components.first()).awaitAsOneOrNull()

    private fun deviceOf(row: SelectNotices): AccountDevice? {
        val id = row.device_id ?: return null
        val lastSeen = row.device_last_seen ?: return null
        return AccountDevice(id, row.device_name, DeviceKind.of(row.device_kind), lastSeen)
    }
}
