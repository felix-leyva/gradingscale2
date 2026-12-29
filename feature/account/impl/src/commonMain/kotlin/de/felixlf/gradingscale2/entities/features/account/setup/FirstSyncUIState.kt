package de.felixlf.gradingscale2.entities.features.account.setup

/** [presentation] grows when a window which the teacher has swiped away must show again. */
internal data class FirstSyncUIState(
    val step: FirstSyncStep = FirstSyncStep.Hidden,
    val isBusy: Boolean = false,
    val hasSignOutFailed: Boolean = false,
    val presentation: Int = 0,
)
