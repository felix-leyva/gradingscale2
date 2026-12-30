import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/** Writes `environment.txt`, by which the Docker build tells what it was handed. */
@DisableCachingByDefault(because = "Writing one word is faster than the cache")
abstract class WriteEnvironmentTask : DefaultTask() {
    @get:Input
    abstract val environment: Property<String>

    @get:OutputDirectory
    abstract val folder: DirectoryProperty

    @TaskAction
    fun write() = folder.file("environment.txt").get().asFile.writeText("${environment.get()}\n")
}
