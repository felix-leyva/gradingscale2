package de.felixlf.gradingscale2.features.import.dialogs

import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO

/** What may be shown of a catalogue entry's source. The host is the link text, so that a teacher sees where it leads. */
internal data class CatalogueSource(val url: String, val host: String, val checkedOn: CheckDate?)

private val plainHttpsAddress = Regex("""^https://([a-z0-9-]+(\.[a-z0-9-]+)+)(/\S*)?$""", RegexOption.IGNORE_CASE)

/** Null for anything but a plain https address with a host name: no user info, port or blanks. */
internal fun GradeScaleDTO.catalogueSource(): CatalogueSource? {
    val url = source ?: return null
    val host = plainHttpsAddress.matchEntire(url)?.groupValues?.get(1) ?: return null
    return CatalogueSource(url = url, host = host.lowercase().removePrefix("www."), checkedOn = CheckDate.parseOrNull(checked))
}
