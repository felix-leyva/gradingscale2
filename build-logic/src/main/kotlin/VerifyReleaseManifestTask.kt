import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Keeps Compose preview / tooling components out of release APKs and bundles.
 */
@DisableCachingByDefault(because = "Reads a single small manifest; caching would cost more than running")
abstract class VerifyReleaseManifestTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @TaskAction
    fun verify() {
        val application = parse(mergedManifest.get().asFile).elements("application").singleOrNull()
            ?: throw GradleException("merged release manifest: no single <application>")
        val offenders = COMPONENT_TAGS.flatMap { tag ->
            application.elements(tag)
                .map { it.getAttributeNS(ANDROID_NAMESPACE, "name") }
                .filter(::isDevToolComponent)
                .map { "<$tag android:name=\"$it\">" }
        }
        if (offenders.isNotEmpty()) {
            throw GradleException(
                "Release manifest contains development/tooling components:\n" +
                    offenders.joinToString("\n") { "- $it" },
            )
        }
    }

    private fun isDevToolComponent(name: String): Boolean =
        name.endsWith(".PreviewActivity") || name.contains(".ui.tooling.")

    private fun parse(file: File): Element = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(file)
        .documentElement

    private fun Element.elements(tag: String): List<Element> {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private companion object {
        const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
        val COMPONENT_TAGS = listOf("activity", "activity-alias", "service", "receiver", "provider")
    }
}
