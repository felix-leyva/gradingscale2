import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/** Writes the google-services.json of a development build, away from the production file of :androidApp. */
@DisableCachingByDefault(because = "Writing one small file is faster than the cache")
abstract class WriteGoogleServicesTask : DefaultTask() {
    @get:Input
    abstract val json: Property<String>

    @get:OutputFile
    abstract val file: RegularFileProperty

    @TaskAction
    fun write() = file.get().asFile.writeText(json.get())
}
