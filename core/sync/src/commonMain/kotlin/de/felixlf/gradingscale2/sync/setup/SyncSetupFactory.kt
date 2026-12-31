package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.daos.PreferencesDao
import de.felixlf.gradingscale2.entities.examples.ShippedExamples
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.sync.EmailConfirmation
import de.felixlf.gradingscale2.sync.SyncParts
import kotlinx.coroutines.CoroutineScope

/**
 * The one [SyncSetup] of the app, beside [de.felixlf.gradingscale2.sync.syncService] with the same [parts], behind the
 * release switch. [scope] as there: as long as the process, with a `SupervisorJob`.
 * No defaults: a new part is a compile error in the app.
 */
fun syncSetup(
    parts: SyncParts,
    builtInScales: GradeScaleGenerator,
    examples: ShippedExamples,
    preferences: PreferencesDao,
    scope: CoroutineScope,
): SyncSetup {
    val deletion = DeletionWatch(parts.deletions, parts.localData)
    val outlines = FirstSyncOutlines()
    val takeOver = AccountTakeOver(parts.store, parts.accounts, { deletion.isPending.value }, outlines, parts.newDeviceId, parts.newId)
    val look = AccountLook(parts.server, parts.accounts, parts.newDeviceId)
    return SyncSetupImpl(
        accounts = parts.accounts,
        feed = parts.feed,
        deletion = deletion,
        confirmation = EmailConfirmation(parts.accounts, parts.visibility),
        waits = SetupWaits(parts.visibility, parts.connection),
        setup = SetupRun(look, takeOver, builtInScales, examples, preferences, deletion, parts.installationId),
        otherData = OtherData(parts.store),
        look = look,
        firstSync = FirstSyncWatch(parts.store, parts.feed, outlines),
        scope = scope,
    )
}
