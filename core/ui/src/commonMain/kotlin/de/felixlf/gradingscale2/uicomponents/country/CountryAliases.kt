package de.felixlf.gradingscale2.uicomponents.country

/**
 * Other names people type, in English, German and Spanish, by code. For searching and for matching the filed names of
 * the public grade scales; a screen shows the names of its [CountryCatalog].
 */
internal val countryAliases: Map<String, List<String>> = mapOf(
    "AE" to listOf("UAE", "VAE", "Emiratos"),
    "BY" to listOf("Weißrussland"),
    "CD" to listOf("Democratic Republic of the Congo", "Democratic Republic of Congo", "DR Congo"),
    "CG" to listOf("Republic of the Congo", "Republic of Congo"),
    "CI" to listOf("Ivory Coast", "Cote d Ivoire", "Elfenbeinküste", "Costa de Marfil"),
    "CV" to listOf("Cabo Verde"),
    "CZ" to listOf("Czech Republic", "Tschechische Republik", "República Checa"),
    "GB" to listOf(
        "UK",
        "Great Britain",
        "Britain",
        "England",
        "Scotland",
        "Wales",
        "Northern Ireland",
        "Großbritannien",
        "Schottland",
        "Nordirland",
        "Gran Bretaña",
        "Inglaterra",
        "Escocia",
        "Gales",
        "Irlanda del Norte",
    ),
    "MK" to listOf("Mazedonien", "Macedonia"),
    "MM" to listOf("Birma", "Burma", "Birmania"),
    "MO" to listOf("Macau"),
    "NL" to listOf("Holland", "Holanda"),
    "PS" to listOf("Palestine"),
    "SZ" to listOf("Swaziland", "Swasiland", "Suazilandia"),
    "TL" to listOf("East Timor"),
    "TR" to listOf("Turkey"),
    "US" to listOf(
        "USA",
        "US",
        "United States of America",
        "America",
        "Vereinigte Staaten von Amerika",
        "Amerika",
        "Estados Unidos de América",
        "EEUU",
        "EE. UU.",
    ),
    "VA" to listOf("Holy See", "Vatikan", "Vaticano"),
    "VN" to listOf("Viet Nam"),
)
