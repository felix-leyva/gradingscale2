import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/** Keeps the Activity which takes Google's answer out of reach in a build without accounts; see [googleReturnProblems]. */
@DisableCachingByDefault(because = "Reads a single small manifest; caching would cost more than running")
abstract class VerifyGoogleReturnTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:Input
    abstract val accountFeatures: Property<Boolean>

    @TaskAction
    fun verify() {
        val problems = googleReturnProblems(mergedManifest.get().asFile, accountFeatures.get())
        if (problems.isNotEmpty()) {
            throw GradleException(
                "The way back of Google's sign-in is wrong in the merged manifest:\n" + problems.joinToString("\n") { "- $it" },
            )
        }
    }
}
