package de.felixlf.gradingscale2.sync.setup

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.store.NewOwner
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.sync.mayNotSyncYet
import kotlinx.collections.immutable.ImmutableList

/**
 * Gives the data of this device its owner, in one transaction: a stop anywhere leaves everything as it was, or the normal
 * sync goes on. Nothing of one account is ever beside the uid of another.
 */
internal class AccountTakeOver(
    private val store: SyncStore,
    private val accounts: AccountService,
    private val isDeletionPending: () -> Boolean,
    private val outlines: FirstSyncOutlines,
    private val newDeviceId: () -> String,
    private val newId: () -> String,
) {
    /** [installationId] of this installation, stored already: it cannot be written in the transaction. */
    suspend fun apply(
        choice: TakeOverChoice,
        snapshot: AccountSnapshot,
        shipped: ImmutableList<GradeScale>,
        installationId: String,
    ): TakeOverResult =
        store.transaction { takeOver(choice, snapshot, shipped, installationId) }
            .getOrElse { TakeOverResult.Failed(SetupObstacle.TryLater) }

    private suspend fun SyncTransaction.takeOver(
        choice: TakeOverChoice,
        snapshot: AccountSnapshot,
        shipped: ImmutableList<GradeScale>,
        installationId: String,
    ): TakeOverResult {
        val account = allowedAccount(snapshot.uid) ?: return TakeOverResult.Refused
        val local = localContent()
        val moment = TakeOverMoment(state.read(), localData.unsentChanges(), local, snapshot, BuiltInScales(shipped), account)
        return when (val verdict = TakeOverRule.judge(choice, moment)) {
            TakeOverVerdict.Stale -> TakeOverResult.Refused
            is TakeOverVerdict.AskAgain -> TakeOverResult.Ask(verdict.question)
            is TakeOverVerdict.Proceed -> {
                val changedScales = changeOwner(verdict, moment, shipped, installationId)
                val outline = outlineOf(moment, verdict.removesLocal)
                // Both can have changed while the rows were written: fail, or a deleted account would be adopted
                check(allowedAccount(snapshot.uid) != null) { "No longer allowed" }
                // Before the commit: the new owner is followed as soon as it is stored
                outlines.record(outline)
                TakeOverResult.Done(changedScales)
            }
        }
    }

    /** From the rows as they are after the writes, against what they were before for whose work moves. */
    private suspend fun SyncTransaction.outlineOf(moment: TakeOverMoment, removesLocal: Boolean): FirstSyncOutline {
        val account = moment.snapshot.content
        val direction = FirstSyncOutline.directionOf(
            hasOwnDataHere = !removesLocal && OwnData.isIn(moment.local, moment.builtIns),
            accountHasOwnData = OwnData.isIn(account, moment.builtIns),
            accountHasRows = account.hasRows,
        )
        val storedKeys = SyncCollectionType.entries.flatMap { localData.keys(it) }
        return FirstSyncOutline.of(moment.snapshot.uid, direction, storedKeys, account)
    }

    private fun allowedAccount(uid: String): Account? {
        if (isDeletionPending()) return null
        val session = accounts.session.value as? AccountSession.SignedIn
        return session?.account?.takeIf { it.uid == uid && !it.mayNotSyncYet }
    }

    /** Returns whether a scale was written or removed. */
    private suspend fun SyncTransaction.changeOwner(
        verdict: TakeOverVerdict.Proceed,
        moment: TakeOverMoment,
        shipped: ImmutableList<GradeScale>,
        installationId: String,
    ): Boolean {
        val account = moment.snapshot.content
        // Always, so that nothing about another account can stay. Capture is off afterwards.
        localData.forgetAccount()
        val changedScales = if (verdict.removesLocal) {
            localData.removeAll(verdict.keepsCalculator)
            true
        } else {
            combine(moment, shipped)
        }
        if (account.hasRows) localData.setBuiltInScalesCreated() else localData.createBuiltInScales(shipped)
        state.adopt(NewOwner(moment.snapshot.uid, moment.account.email, newDeviceId(), installationId))
        localData.markAll()
        // With nothing on either side no sync would ever store an epoch, and setting up would not end
        if (!account.hasRows && changes.pending().isEmpty()) state.setFirstSyncDone()
        return changedScales
    }

    private suspend fun SyncTransaction.combine(moment: TakeOverMoment, shipped: ImmutableList<GradeScale>): Boolean {
        val steps = CombinePlanner.plan(moment.local, moment.snapshot.content, shipped, newId)
        write(steps)
        return steps.changeScales()
    }
}
