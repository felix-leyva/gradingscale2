package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.AccountDeviceList
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.usecases.account.SignOutProblem
import kotlinx.collections.immutable.persistentListOf

internal val rowKey = RowKey(SyncCollectionType.Classes, persistentListOf("k"))

internal val notSignedOut: SignOutProblem = SignOutProblem.NotSignedOut(AccountError.Unexpected("sign_out"))

internal val otherTeacher = testAccount(email = "b@example.com").copy(uid = "uid-2")

internal val devicesOfTheOwner = AccountDeviceList(
    own = AccountDevice("here", "Pixel 8", DeviceKind.Phone, lastSeen = 0),
    others = persistentListOf(AccountDevice("there", "Laptop of A", DeviceKind.Computer, lastSeen = 0)),
)

internal val classIsBack =
    SyncNotice.ClassIsBack(1, rowKey, device = null, className = "9b", evaluationName = "Oral", wasDeletedHere = false)
