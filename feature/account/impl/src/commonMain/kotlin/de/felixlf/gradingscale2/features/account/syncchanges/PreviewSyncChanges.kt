package de.felixlf.gradingscale2.features.account.syncchanges

import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIState
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.toSyncChanges
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

/** The four lines of screen 14, with made-up names. */
internal fun previewSyncChanges(): SyncChangesUIState {
    val device = AccountDevice(id = "d", name = "Windows", kind = null, lastSeen = 0)
    val rubric = previewRowKey(SyncCollectionType.Rubrics, "r")
    val notices = persistentListOf(
        SyncNotice.DeletedElsewhere(
            id = 4,
            subject = previewRowKey(SyncCollectionType.Students, "s"),
            device = device,
            name = "Lena Hoffmann",
            evaluationName = null,
            lostGrades = 3,
            otherLostChanges = 0,
        ),
        SyncNotice.RubricCombined(3, rubric, device, "Oral exam", persistentSetOf(), persistentSetOf(RubricPart.Criteria)),
        previewSetAside(id = 2, isSeen = false),
        SyncNotice.ClassIsBack(1, previewRowKey(SyncCollectionType.Classes, "k"), device, "7b", "Reading test", wasDeletedHere = false),
        SyncNotice.NotAccepted(previewRowKey(SyncCollectionType.Rubrics, "p"), "Presentation", null, isDeletion = false, code = "X"),
    )
    return SyncChangesUIState(isLoaded = true, changes = notices.toSyncChanges(), isAllElseSynced = true)
}

internal fun previewSetAside(id: Long, isSeen: Boolean, count: Int = 2): SyncNotice.GradesSetAside {
    val grades = (1..count).map { number ->
        val isJonas = number % 2 == 1
        SetAsideGrade(
            grade = SyncItem.CriterionGrade("e", "s$number", "c", "l"),
            rubricId = "r",
            rubricName = "Oral exam",
            evaluationName = "Term 1 oral",
            studentName = if (isJonas) "Jonas Weber" else "Mia Schulz",
            criterionName = "Pronunciation",
            levelName = if (isJonas) "2" else "1",
            percent = if (isJonas) 0.8 else 0.95,
            levelText = if (isJonas) "Clear, small slips" else "Very clear",
        )
    }.toImmutableList()
    val device = AccountDevice(id = "d", name = "Windows", kind = null, lastSeen = 0)
    return SyncNotice.GradesSetAside(id, previewRowKey(SyncCollectionType.Rubrics, "r"), device, "Oral exam", grades, isSeen)
}

internal fun previewLevelsGone(id: Long, gradeCount: Int = 3): SyncNotice.LevelsGone {
    val device = AccountDevice(id = "d", name = "Windows", kind = null, lastSeen = 0)
    return SyncNotice.LevelsGone(id, previewRowKey(SyncCollectionType.Rubrics, "o"), device, "Oral", gradeCount)
}

internal fun previewScaleGone(id: Long, isScaleLocked: Boolean): SyncNotice.ScaleGone {
    val device = AccountDevice(id = "d", name = "Windows", kind = null, lastSeen = 0)
    val rubricName = if (isScaleLocked) "Lab report" else "Presentation"
    return SyncNotice.ScaleGone(id, previewRowKey(SyncCollectionType.Rubrics, rubricName), device, rubricName, isScaleLocked)
}

internal fun previewRubricBack(id: Long, deleted: DeletedWhere): SyncNotice.RubricIsBack {
    val device = AccountDevice(id = "d", name = "Windows", kind = null, lastSeen = 0)
    return SyncNotice.RubricIsBack(id, previewRowKey(SyncCollectionType.Rubrics, "b"), device, "Oral exam", "Reading test", deleted)
}

internal fun previewRowKey(collection: SyncCollectionType, id: String): RowKey =
    RowKey(collection, List(collection.keySize) { id }.toImmutableList())
