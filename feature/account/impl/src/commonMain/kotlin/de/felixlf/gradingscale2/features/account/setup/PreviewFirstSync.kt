package de.felixlf.gradingscale2.features.account.setup

import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncStep
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.entities.sync.setup.DataCounts
import de.felixlf.gradingscale2.entities.sync.setup.FirstSyncPart
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SyncGroup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import kotlinx.collections.immutable.persistentListOf
import kotlin.time.Duration.Companion.days

/** Fictional data for the previews. */
internal val previewBothHaveData = FirstSyncStep.BothHaveData(
    question = SyncSetupQuestion.BothHaveData(
        accountUid = "a",
        here = DataCounts(rubrics = 2, classes = 3, students = 14, evaluations = 4, ownScales = 0),
        inAccount = DataCounts(rubrics = 3, classes = 2, students = 11, evaluations = 2, ownScales = 1),
        lastDevice = AccountDevice(id = "d", name = "Windows", kind = DeviceKind.Computer, lastSeen = 0),
        lastChange = 0,
    ),
    usesAccountOnly = false,
    isAskedAgain = false,
    changedAgo = 1.days,
)

internal val previewOtherAccount = FirstSyncStep.OtherAccount(
    question = SyncSetupQuestion.DataOfOtherAccount(
        ownerUid = "m",
        accountUid = "a",
        ownerEmail = "maria@example.com",
        signedInEmail = "felix@example.com",
        unsentChanges = 4,
    ),
    replaces = false,
    isAskedAgain = false,
)

internal val previewStudentDataTerms = FirstSyncStep.StudentDataTerms(
    question = SyncSetupQuestion.AcceptTerms(accountUid = "a"),
    isAskedAgain = false,
)

internal val previewProgress = FirstSyncStep.Progress(
    direction = SetupDirection.Combine,
    parts = persistentListOf(
        FirstSyncPart(SyncGroup.Scales, done = 8, total = 8),
        FirstSyncPart(SyncGroup.Rubrics, done = 9, total = 9),
        FirstSyncPart(SyncGroup.ClassesAndPupils, done = 6, total = 16),
        FirstSyncPart(SyncGroup.EvaluationsAndGrades, done = 0, total = 8),
    ),
)

internal val previewProgressWithoutTotals = FirstSyncStep.Progress(
    direction = SetupDirection.Download,
    parts = persistentListOf(
        FirstSyncPart(SyncGroup.Scales, done = 8, total = null),
        FirstSyncPart(SyncGroup.Rubrics, done = 2, total = null),
        FirstSyncPart(SyncGroup.ClassesAndPupils, done = 0, total = null),
        FirstSyncPart(SyncGroup.EvaluationsAndGrades, done = 0, total = null),
    ),
)
