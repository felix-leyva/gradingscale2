package de.felixlf.gradingscale2.entities.sharing

/**
 * A search result. The text keys are computed here and not read from the server, so that the folding can improve
 * without leaving older shares behind.
 */
data class SharedEntry(
    val id: ShareId,
    val type: SharedType,
    val country: String,
    val name: String,
    val city: String?,
    val subject: String?,
    /** Main criteria of a rubric, grades of a scale. The server does not check it against the content. */
    val count: Int?,
    val levelCount: Int?,
    val createdAt: Long,
    val by: SharerCode,
) {
    val nameKey: String = SearchKey.of(name)
    val cityKey: String? = city?.let(SearchKey::of)
    val subjectKey: String? = subject?.let(SearchKey::of)
}
