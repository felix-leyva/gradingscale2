import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Fails with every one of the [problems], so that they are fixed in one go. It gets the findings and not the values: an
 * input ends up in the configuration cache. Without outputs, so it is never up to date.
 */
@DisableCachingByDefault(because = "It only refuses")
abstract class RefuseIncompleteReleaseTask : DefaultTask() {
    @get:Input
    abstract val problems: ListProperty<String>

    @TaskAction
    fun check() {
        val found = problems.get()
        if (found.isNotEmpty()) throw GradleException("Not to be published:\n" + found.joinToString("\n") { "- $it" })
    }
}
