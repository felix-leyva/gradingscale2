package de.felixlf.gradingscale2.uicomponents

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.uicomponents.country.Countries
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_provenance_country
import de.felixlf.gradingscale2.core.ui.resources.shared_provenance_place
import de.felixlf.gradingscale2.core.ui.resources.shared_provenance_rubric
import de.felixlf.gradingscale2.core.ui.resources.shared_provenance_scale
import org.jetbrains.compose.resources.stringResource

/** Where a copy came from; without a place where this device did not import it itself. */
@Composable
fun importedFromText(item: ImportedItem): String {
    val country = item.country?.let { Countries.byCode(it)?.name ?: it }
    val city = item.city
    return when {
        country == null -> stringResource(
            when (item.type) {
                SharedType.GradeScales -> Res.string.shared_provenance_scale
                SharedType.Rubrics -> Res.string.shared_provenance_rubric
            },
        )
        city == null -> stringResource(Res.string.shared_provenance_country, country)
        else -> stringResource(Res.string.shared_provenance_place, country, city)
    }
}
