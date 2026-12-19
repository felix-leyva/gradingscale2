package de.felixlf.gradingscale2.tools.preview

import java.io.File

/**
 * Resolves the opt-in preview output directory so CI unit tests stay fast no-ops unless explicitly enabled.
 */
object PreviewOutputResolver {
    const val OUTPUT_DIR_PROPERTY: String = "preview.outputDir"
    const val OUTPUT_DIR_ENV: String = "PREVIEW_OUTPUT_DIR"

    /** Returns the target directory with `preview.outputDir` taking precedence over `PREVIEW_OUTPUT_DIR`. */
    fun resolve(
        systemProperty: String? = System.getProperty(OUTPUT_DIR_PROPERTY),
        envValue: String? = System.getenv(OUTPUT_DIR_ENV),
    ): File? {
        val raw = systemProperty?.takeIf { it.isNotBlank() }
            ?: envValue?.takeIf { it.isNotBlank() }
            ?: return null
        return File(raw.trim())
    }
}
