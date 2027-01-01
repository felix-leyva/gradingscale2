package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer

/** The call of [SyncSetup] which carries out what the teacher said to [step]. */
internal suspend fun SyncSetup.answer(step: FirstSyncStep.Question): SyncSetupAnswer = when (step) {
    is FirstSyncStep.BothHaveData -> if (step.usesAccountOnly) useAccountData(step.question) else combine(step.question)
    is FirstSyncStep.OtherAccount -> replaceOtherData(step.question)
    is FirstSyncStep.StudentDataTerms -> acceptTerms(step.question)
}
