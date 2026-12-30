package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A cheap guard: texts of the app belong into the string resources of :core:ui, or they stay English in every language.
 * It reads the sources and sees literals passed straight to `Text(`, `text =`, `contentDescription =` and the like. It
 * cannot see a literal returned by a function, held by a UIState or chosen by an `if`. Previews are not looked at.
 */
class HardCodedTextTest {
    @Test
    fun `no screen writes a text as a literal`() {
        val sources = sourceFiles()
        assertTrue(sources.size > MINIMUM_FILES, "only ${sources.size} files found from ${File(".").absolutePath}")

        val found = sources.flatMap { file -> HardCodedTextScanner.literals(file.readText()).map { "${file.path}: \"$it\"" } }

        assertEquals(emptyList(), found)
    }

    @Test
    fun `a literal with a word is found, also with a template`() {
        val source = """
            Text("Hello")
            Text(
                "Goodbye",
            )
            Text(text = "${'$'}n items")
            Icon(contentDescription = "Edit ${'$'}{grade.name}")
        """.trimIndent()

        assertEquals(
            listOf("Hello", "Goodbye", "\$n items", "Edit \${grade.name}"),
            HardCodedTextScanner.literals(source),
        )
    }

    @Test
    fun `signs, animation labels and previews are not texts`() {
        val source = """
            Text("${'$'}a · ${'$'}b")
            Text("-1.0")
            animateColorAsState(color, label = "bg_color")

            private fun CardPreviewBody() {
                Text("Sample")
            }

            @Preview
            @Composable
            private fun CardSample() = Text("Another sample")
        """.trimIndent()

        assertEquals(emptyList(), HardCodedTextScanner.literals(source))
    }

    @Test
    fun `what follows a preview helper is looked at again`() {
        val source = """
            private fun CardPreviewBody() {
                Text("Sample")
            }

            @Composable
            private fun Card() = Text("Shipped")
        """.trimIndent()

        assertEquals(listOf("Shipped"), HardCodedTextScanner.literals(source))
    }

    private fun sourceFiles(): List<File> {
        val features = File("../feature").listFiles().orEmpty().map { File(it, "impl/src") }
        return (listOf(File("src"), File("../core/ui/src")) + features)
            .flatMap { it.listFiles().orEmpty().filter { set -> set.name.endsWith("Main") } }
            .flatMap { set -> set.walk().filter { it.extension == "kt" && "Preview" !in it.name } }
    }

    private companion object {
        const val MINIMUM_FILES = 200
    }
}
