package de.felixlf.gradingscale2.features.account.delete

import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountStep
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIState
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.usecases.account.DeletionOverview
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner

/** For previews: the numbers of v2 09. */
internal val previewDeletion = DeleteAccountUIState(
    step = DeleteAccountStep.Confirm,
    overview = DeletionOverview(
        counts = LocalDataOverview(rubrics = 3, classes = 3, students = 25, evaluations = 6, syncedUid = "uid"),
        ownScales = 2,
        belongsTo = LocalDataOwner.ThisAccount,
    ),
)
