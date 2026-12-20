package de.felixlf.gradingscale2.entities.rubric

/** What a scale switch did to the descriptors. No strings in the domain: the editor maps each value to its text. */
enum class ScaleChangeOutcome {
    /** The active level keys did not change (custom levels): descriptors untouched. */
    LevelsUnchanged,

    /** At least one descriptor was copied onto the new levels by midpoint: the teacher should check them. */
    DescriptorsCopied,

    /** Nothing had to be copied, and texts written earlier for the new levels are shown again ("are back"). */
    DescriptorsRestored,

    /** No written leaf descriptor on either side. */
    NoDescriptors,
}
