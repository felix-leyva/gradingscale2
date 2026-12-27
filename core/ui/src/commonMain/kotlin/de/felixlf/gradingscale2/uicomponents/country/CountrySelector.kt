package de.felixlf.gradingscale2.uicomponents.country

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout

/**
 * A country field which opens a searchable list, in a sheet on a phone and a dialog on a wide window: 249 entries are
 * too many for a menu. [errorText] marks a form field as wrong or missing.
 */
@Composable
fun CountrySelector(
    selectedCode: String?,
    onSelectCountry: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    enabled: Boolean = true,
) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    CountryField(
        selectedCode = selectedCode,
        label = label,
        errorText = errorText,
        onClick = { isPicking = true },
        modifier = modifier,
        enabled = enabled,
    )
    if (isPicking) {
        AdaptiveModal(layout = currentAdaptiveLayout(), onDismissRequest = { isPicking = false }) {
            CountryPickerContent(
                query = rememberTextFieldState(),
                title = label,
                selectedCode = selectedCode,
                deviceCode = deviceCountryCode(),
                onPick = { code ->
                    isPicking = false
                    onSelectCountry(code)
                },
            )
        }
    }
}
