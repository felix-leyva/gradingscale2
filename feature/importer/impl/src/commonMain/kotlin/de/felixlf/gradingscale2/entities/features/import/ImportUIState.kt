package de.felixlf.gradingscale2.entities.features.import

import androidx.compose.runtime.Stable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_grade_open_import_dialog_error
import de.felixlf.gradingscale2.entities.models.remote.Country
import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource

@Stable
internal data class ImportUIState(
    val countryGradingScales: ImmutableList<CountryGradingScales>,
    val displayedGradeScaleDTO: GradeScaleDTO?,
    val selectedCountry: Country?,
    val error: StringResource?,
    val isLoading: Boolean,
    /** Separate from [error], which replaces the whole screen with a reload view: the preview must stay to retry. */
    val saveFailed: Boolean = false,
) {
    val shownCountryGradingScales = selectedCountry?.let { country ->
        countryGradingScales.filter { it.country == country }.toImmutableList()
    } ?: countryGradingScales

    val uniqueCountryNames = countryGradingScales
        .map { it.country }
        .distinct()
        .sorted()
        .toImmutableList()

    /** [error] is about the scale which was tapped, so the list itself is fine. */
    val openFailed: Boolean = error == Res.string.import_grade_open_import_dialog_error
}
