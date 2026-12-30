import java.io.File
import org.gradle.api.Project

/**
 * A file of the development environment. They lie outside the repository, so every worktree finds them and none can be
 * mistaken for a production file. The scripts in firebase/review look in the same folder.
 */
fun Project.developmentFile(name: String): File {
    val folder = providers.environmentVariable("GRADINGSCALE_CONFIG_DIR").orNull?.takeIf { it.isNotBlank() }
        ?: "${providers.systemProperty("user.home").get()}/.config/gradingscale2"
    return rootProject.file(folder).resolve("development").resolve(name)
}
