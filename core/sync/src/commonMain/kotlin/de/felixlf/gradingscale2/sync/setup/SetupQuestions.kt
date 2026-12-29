package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion

/** The questions to the teacher, from what a look and the database say. */
internal object SetupQuestions {
    fun bothHaveData(local: LocalContent, snapshot: AccountSnapshot, builtIns: BuiltInScales) = SyncSetupQuestion.BothHaveData(
        accountUid = snapshot.uid,
        here = OwnData.countsOf(local, builtIns),
        inAccount = OwnData.countsOf(snapshot.content, builtIns),
        lastDevice = lastSeenDevice(snapshot.devices, ownDeviceId = null),
        lastChange = snapshot.lastWrite,
    )

    fun otherData(ownerUid: String, ownerEmail: String?, account: Account, unsentChanges: Int) =
        SyncSetupQuestion.DataOfOtherAccount(
            ownerUid = ownerUid,
            accountUid = account.uid,
            ownerEmail = ownerEmail,
            signedInEmail = account.email,
            unsentChanges = unsentChanges,
        )
}
