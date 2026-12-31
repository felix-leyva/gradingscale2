package de.felixlf.gradingscale2.uicomponents.country

import androidx.compose.ui.text.intl.Locale

/** The country of the device's language settings, to preselect; null where they name none which [Countries] knows. */
fun deviceCountryCode(): String? = Locale.current.region.uppercase().takeIf(Countries::isCountry)
