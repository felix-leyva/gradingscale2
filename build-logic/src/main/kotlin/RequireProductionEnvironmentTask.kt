import org.gradle.api.DefaultTask
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/** Without outputs, so it is never up to date and the refusal cannot be skipped. */
@DisableCachingByDefault(because = "It only refuses")
abstract class RequireProductionEnvironmentTask : DefaultTask() {
    @get:Input
    abstract val environment: Property<String>

    @TaskAction
    fun check() {
        require(environment.get() == BuildEnvironment.Production.gradleName) {
            "This makes something to hand out, and a development build must never be: " +
                "pass -P$ENVIRONMENT_PROPERTY=production on the command line"
        }
    }
}
