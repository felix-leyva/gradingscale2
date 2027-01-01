package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.StudentDataTerms
import de.felixlf.gradingscale2.entities.sync.setup.DataCounts
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion

/**
 * Whether a take-over may go on, from the rows as they are when it writes. An answer only holds for what was shown: consent
 * to 3 classes is none to 4, and "use my account" none to an account that lost data since. This is also the gate of the terms
 * for students' data (#476): data gets its owner only here, and without an owner no row is sent. Pure.
 */
internal object TakeOverRule {
    fun judge(choice: TakeOverChoice, moment: TakeOverMoment): TakeOverVerdict {
        val verdict = withoutTerms(choice, moment)
        val isAccepted = StudentDataTerms.isAccepted(moment.snapshot.acceptedTerms)
        return if (isAccepted || !verdict.waitsForTerms()) verdict else askForTerms(choice, moment)
    }

    /** What could be lost with the data of another account is asked before any question about the signed-in one. */
    private fun TakeOverVerdict.waitsForTerms(): Boolean = when (this) {
        is TakeOverVerdict.Proceed -> true
        is TakeOverVerdict.AskAgain -> question !is SyncSetupQuestion.DataOfOtherAccount
        TakeOverVerdict.Stale -> false
    }

    private fun askForTerms(choice: TakeOverChoice, moment: TakeOverMoment) =
        TakeOverVerdict.AskAgain(SyncSetupQuestion.AcceptTerms(moment.account.uid, after = choice.replaced))

    private fun withoutTerms(choice: TakeOverChoice, moment: TakeOverMoment): TakeOverVerdict = when (choice) {
        TakeOverChoice.Automatic -> automatic(moment)
        is TakeOverChoice.Combine -> combine(choice.question, moment)
        is TakeOverChoice.UseAccountData -> useAccountData(choice.question, moment)
        is TakeOverChoice.ReplaceOtherData -> replace(choice.question, moment)
        is TakeOverChoice.AcceptTerms -> choice.replaced?.let { replace(it, moment) } ?: automatic(moment)
    }

    private fun automatic(moment: TakeOverMoment): TakeOverVerdict {
        val isAsked = SetupSituation.needsAnswer(
            hasOwnDataHere = OwnData.isIn(moment.local, moment.shipped),
            accountHasData = OwnData.isIn(moment.snapshot.content, moment.shipped),
        )
        return when {
            moment.owner.uid != null -> TakeOverVerdict.Stale
            isAsked -> askAboutBoth(moment)
            else -> TakeOverVerdict.Proceed(removesLocal = false)
        }
    }

    private fun combine(shown: SyncSetupQuestion.BothHaveData, moment: TakeOverMoment): TakeOverVerdict {
        if (!isStillFor(shown, moment)) return TakeOverVerdict.Stale
        val isMore = hereNow(moment).exceeds(shown.here) || inAccountNow(moment).exceeds(shown.inAccount)
        return if (isMore) askAboutBoth(moment) else TakeOverVerdict.Proceed(removesLocal = false)
    }

    /** The account must still hold what was shown, or removing the data here would leave the teacher with less than seen. */
    private fun useAccountData(shown: SyncSetupQuestion.BothHaveData, moment: TakeOverMoment): TakeOverVerdict {
        if (!isStillFor(shown, moment)) return TakeOverVerdict.Stale
        val isAnother = hereNow(moment).exceeds(shown.here) ||
            shown.inAccount.exceeds(inAccountNow(moment)) ||
            !OwnData.isIn(moment.snapshot.content, moment.shipped)
        return if (isAnother) askAboutBoth(moment) else TakeOverVerdict.Proceed(removesLocal = true, keepsCalculator = true)
    }

    private fun replace(shown: SyncSetupQuestion.DataOfOtherAccount, moment: TakeOverMoment): TakeOverVerdict {
        val owner = moment.owner.uid
        val isStillFor = owner == shown.ownerUid && moment.account.uid == shown.accountUid && owner != moment.account.uid
        return when {
            !isStillFor -> TakeOverVerdict.Stale
            moment.unsentChanges > shown.unsentChanges -> TakeOverVerdict.AskAgain(
                SetupQuestions.otherData(shown.ownerUid, moment.owner.accountEmail, moment.account, moment.unsentChanges),
            )
            else -> TakeOverVerdict.Proceed(removesLocal = true, keepsCalculator = false)
        }
    }

    private fun isStillFor(shown: SyncSetupQuestion.BothHaveData, moment: TakeOverMoment): Boolean =
        moment.owner.uid == null && shown.accountUid == moment.account.uid

    private fun askAboutBoth(moment: TakeOverMoment) =
        TakeOverVerdict.AskAgain(SetupQuestions.bothHaveData(moment.local, moment.snapshot, moment.shipped))

    private fun hereNow(moment: TakeOverMoment) = OwnData.countsOf(moment.local, moment.shipped)

    private fun inAccountNow(moment: TakeOverMoment) = OwnData.countsOf(moment.snapshot.content, moment.shipped)

    private fun DataCounts.exceeds(other: DataCounts): Boolean = rubrics > other.rubrics ||
        classes > other.classes ||
        students > other.students ||
        evaluations > other.evaluations ||
        ownScales > other.ownScales
}
