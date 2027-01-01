package de.felixlf.gradingscale2.features.account

import java.util.Locale

/** The renders are in English; the other languages have longer words. */
internal inline fun inGermanAndSpanish(render: (language: String) -> Unit) {
    val before = Locale.getDefault()
    try {
        listOf("de", "es").forEach { language ->
            Locale.setDefault(Locale.forLanguageTag(language))
            render(language)
        }
    } finally {
        Locale.setDefault(before)
    }
}
