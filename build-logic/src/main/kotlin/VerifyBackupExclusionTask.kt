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
 * Keeps student data out of system backups: the merged manifest must switch backup off and name both rule
 * files, and the rule files must exclude every storage domain for every kind of backup and transfer.
 */
@DisableCachingByDefault(because = "Reads three small files; caching would cost more than running")
abstract class VerifyBackupExclusionTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val fullBackupContent: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val dataExtractionRules: RegularFileProperty

    @TaskAction
    fun verify() {
        val problems = manifestProblems() + fullBackupContentProblems() + dataExtractionRulesProblems()
        if (problems.isNotEmpty()) {
            throw GradleException("App data would reach a system backup:\n" + problems.joinToString("\n") { "- $it" })
        }
    }

    private fun manifestProblems(): List<String> {
        val application = parse(mergedManifest.get().asFile).elements("application").singleOrNull()
            ?: return listOf("merged manifest: no single <application>")
        return REQUIRED_ATTRIBUTES.mapNotNull { (name, expected) ->
            val actual = application.getAttributeNS(ANDROID_NAMESPACE, name)
            "merged manifest: android:$name is \"$actual\", must be \"$expected\"".takeIf { actual != expected }
        }
    }

    private fun fullBackupContentProblems(): List<String> {
        val root = parse(fullBackupContent.get().asFile)
        return if (root.tagName == "full-backup-content") {
            sectionProblems("backup_rules.xml", root)
        } else {
            listOf("backup_rules.xml: root must be <full-backup-content>")
        }
    }

    private fun dataExtractionRulesProblems(): List<String> {
        val root = parse(dataExtractionRules.get().asFile)
        return REQUIRED_SECTIONS.flatMap { name ->
            val sections = root.elements(name)
            if (sections.isEmpty()) {
                listOf("data_extraction_rules.xml: <$name> is missing")
            } else {
                sections.flatMap { sectionProblems("data_extraction_rules.xml <$name>", it) }
            }
        }
    }

    private fun sectionProblems(label: String, section: Element): List<String> {
        val includes = section.elements("include").map { "$label: <include domain=\"${it.getAttribute("domain")}\"> is not allowed" }
        val excludedDomains = section.elements("exclude")
            .filter { it.getAttribute("path") in WHOLE_DOMAIN_PATHS }
            .map { it.getAttribute("domain") }
            .toSet()
        return includes + (DOMAINS - excludedDomains).map { "$label: domain \"$it\" is not fully excluded" }
    }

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
        val REQUIRED_ATTRIBUTES = mapOf(
            "allowBackup" to "false",
            "dataExtractionRules" to "@xml/data_extraction_rules",
            "fullBackupContent" to "@xml/backup_rules",
        )
        val REQUIRED_SECTIONS = listOf("cloud-backup", "device-transfer", "cross-platform-transfer")
        val DOMAINS = setOf(
            "root",
            "file",
            "database",
            "sharedpref",
            "external",
            "device_root",
            "device_file",
            "device_database",
            "device_sharedpref",
        )
        val WHOLE_DOMAIN_PATHS = setOf(".", "./")
    }
}
