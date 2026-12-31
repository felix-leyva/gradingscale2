package de.felixlf.gradingscale2.uicomponents.country

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.content_language
import org.jetbrains.compose.resources.stringResource

/** The countries in the language of the texts on the screen; English until those are read (web). */
@Composable
fun localizedCountries(): CountryCatalog = Countries.inLanguage(stringResource(Res.string.content_language))

/** The name to show for a stored code; a code from a newer list is shown as it is. */
@Composable
fun countryName(code: String): String = localizedCountries().byCode(code)?.name ?: code
