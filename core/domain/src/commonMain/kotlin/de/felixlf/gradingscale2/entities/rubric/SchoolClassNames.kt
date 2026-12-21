package de.felixlf.gradingscale2.entities.rubric

/**
 * Class-name equality shared by the web migration and the interim create path (§8.1): trimmed, case-insensitive, and a
 * blank name never matches (each blank group is its own class). Kotlin's Unicode-aware trim and lowercase are used on
 * purpose; SQLite's LOWER/TRIM are ASCII/space-only, an accepted difference between the backends (OQ-6 A).
 */
object SchoolClassNames {
    fun matches(first: String, second: String): Boolean {
        val normalizedFirst = normalize(first)
        return normalizedFirst.isNotEmpty() && normalizedFirst == normalize(second)
    }

    private fun normalize(name: String): String = name.trim().lowercase()
}
