package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.daos.PreferencesDao
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.sync.EmailConfirmation
import de.felixlf.gradingscale2.sync.SyncParts
import kotlinx.coroutines.CoroutineScope

/**
 * The one [SyncSetup] of the app, beside [de.felixlf.gradingscale2.sync.syncService] with the same [parts], behind the
 * release switch. [scope] as there: as long as the process, with a `SupervisorJob`. [newDeviceId] must never give an id twice.
 * No defaults: a new part is a compile error in the app.
 */
fun syncSetup(
    parts: SyncParts,
    builtInScales: GradeScaleGenerator,
    preferences: PreferencesDao,
    newDeviceId: () -> String,
    scope: CoroutineScope,
): SyncSetup {
    val deletion = DeletionWatch(parts.deletions, parts.localData)
    val outlines = FirstSyncOutlines()
    val takeOver = AccountTakeOver(parts.store, parts.accounts, { deletion.isPending.value }, outlines, newDeviceId, parts.newId)
    val look = AccountLook(parts.server, parts.accounts, newDeviceId)
    return SyncSetupImpl(
        accounts = parts.accounts,
        feed = parts.feed,
        deletion = deletion,
        confirmation = EmailConfirmation(parts.accounts, parts.visibility),
        waits = SetupWaits(parts.visibility, parts.connection),
        setup = SetupRun(look, takeOver, builtInScales, preferences, deletion),
        otherData = OtherData(parts.store),
        look = look,
        firstSync = FirstSyncWatch(parts.store, parts.feed, outlines),
        scope = scope,
    )
}
