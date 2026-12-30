package de.felixlf.gradingscale2.tools.preview

import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import java.io.File

private const val FONT_FOLDER = "gradle/test-fonts"
private val fixedFamilies = setOf("DejaVu Sans", "DejaVu Serif")
private val fontStyles = listOf(FontStyle.NORMAL, FontStyle.BOLD)
private val fontExtensions = setOf("ttf", "otf", "ttc")

/** Fails unless this JVM draws text with the fonts of `gradle/test-fonts` only. Does nothing outside Linux. */
fun assertFixedTestFonts() {
    if (!System.getProperty("os.name").startsWith("Linux")) return

    val families = FontMgr.default.run { List(familiesCount, ::getFamilyName) }.toSet()
    check(families == fixedFamilies) { "Expected only the fonts $fixedFamilies, but this JVM has $families" }

    val fontFolder = fixedFontFolder()
    fixedFamilies.forEach { family -> fontStyles.forEach { style -> loadFontFile(family, style) } }
    // The names are not enough: a computer may have DejaVu installed and nothing else, as CI does.
    val fontFiles = mappedFontFiles()
    check(fontFiles.isNotEmpty()) { "No font file is loaded" }
    val foreignFiles = fontFiles.filter { it.parentFile != fontFolder }
    check(foreignFiles.isEmpty()) { "Fonts from outside $fontFolder are loaded: $foreignFiles" }
}

private fun fixedFontFolder(): File {
    val configFile = checkNotNull(System.getenv("FONTCONFIG_FILE")) { "FONTCONFIG_FILE is not set for this JVM" }
    val folder = File(configFile).canonicalFile.parentFile
    check(folder.endsWith(FONT_FOLDER)) { "FONTCONFIG_FILE is $configFile, not in $FONT_FOLDER" }
    return folder
}

/** Skia opens the file of a font only when it needs its glyphs. */
private fun loadFontFile(family: String, style: FontStyle) {
    val typeface = checkNotNull(FontMgr.default.matchFamilyStyle(family, style)) { "$family is missing" }
    Font(typeface, 16f).measureTextWidth("a")
}

private fun mappedFontFiles(): Set<File> = File("/proc/self/maps").readLines()
    .filter { '/' in it }
    .map { File(it.substring(it.indexOf('/'))) }
    .filter { it.extension.lowercase() in fontExtensions }
    .toSet()
