package de.felixlf.gradingscale2.entities.rubric

/**
 * What a change of the scale or of the levels did to the descriptors. No strings in the domain: the editor and the wizard
 * map each value to their texts.
 */
sealed interface ScaleChangeOutcome {
    /** The active level keys did not change (custom levels): descriptors untouched. */
    data object LevelsUnchanged : ScaleChangeOutcome

    /** At least one descriptor was copied onto the new levels by midpoint: the teacher should check them. */
    data object DescriptorsCopied : ScaleChangeOutcome

    /**
     * At least one criterion shows texts again that were written earlier for the new levels ("are back"). Wins over joined
     * and copied, because the texts it had on the old levels are not shown any more.
     */
    data object DescriptorsRestored : ScaleChangeOutcome

    /** No written leaf descriptor on either side. */
    data object NoDescriptors : ScaleChangeOutcome

    /** Wins over copied: a cell now holds more than one text. */
    data class DescriptorsJoined(val joinedCount: Int) : ScaleChangeOutcome

    /** The old levels are unknown: all texts of a criterion are in the best level, called [levelName]. */
    data class DescriptorsGathered(val levelName: String) : ScaleChangeOutcome
}
