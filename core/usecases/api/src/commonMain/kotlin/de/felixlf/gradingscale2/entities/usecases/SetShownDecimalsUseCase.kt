package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import de.felixlf.gradingscale2.entities.settings.ShownDecimals

/** Changes no stored value, only how numbers beside a grade are written. None = the old option stays. */
fun interface SetShownDecimalsUseCase {
    suspend operator fun invoke(option: ShownDecimals): Option<Unit>
}
