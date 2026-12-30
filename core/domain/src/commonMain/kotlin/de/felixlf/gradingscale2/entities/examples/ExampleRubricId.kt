package de.felixlf.gradingscale2.entities.examples

/** Why a prefix: a rubric has no field for its origin, and a schema change is not worth one line of text. Stored: never change it. */
object ExampleRubricId {
    private const val PREFIX: String = "example-"

    /** The same on every device, so that it can be recognised as the app's own example later. */
    const val PREINSTALLED: String = "${PREFIX}oral-presentation"

    fun isExample(rubricId: String): Boolean = rubricId.startsWith(PREFIX)

    /** For an imported copy, so that it is recognised like the preinstalled one. */
    fun of(uuid: String): String = PREFIX + uuid
}
