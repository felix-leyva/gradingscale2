package de.felixlf.gradingscale2.entities.usecases.account

/** What the teacher chose to happen with the data on this device. */
sealed interface SignOutData {
    data object Keep : SignOutData

    /**
     * Everything the teacher made or imported goes, the weighted calculator too, which is not synced and does not come back.
     * [confirmedUnsent]: how many changes that exist only here the teacher has agreed to lose; 0 at first.
     */
    data class Remove(val confirmedUnsent: Int) : SignOutData
}
