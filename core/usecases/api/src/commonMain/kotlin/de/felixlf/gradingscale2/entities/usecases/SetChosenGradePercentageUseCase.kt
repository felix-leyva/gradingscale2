package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage

/** Changes no percentage that is there already: the option counts from the next choice on. None = the old one stays. */
fun interface SetChosenGradePercentageUseCase {
    suspend operator fun invoke(option: ChosenGradePercentage): Option<Unit>
}
