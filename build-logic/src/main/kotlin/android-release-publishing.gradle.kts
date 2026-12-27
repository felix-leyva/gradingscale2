import com.android.build.api.dsl.ApplicationExtension
import java.util.Properties

// Release signing and upload to Play's internal testing track (#259). The key, its passwords and the service account
// stay outside the repository, which is public. Without them a release is built unsigned, as before.
plugins {
    id("com.android.application")
    id("com.github.triplet.play")
}

val releaseDirectory = File(System.getProperty("user.home"), ".config/gradingscale2/release")
val namedSigningFile = providers.gradleProperty("gradingscale.signingFile").orNull?.let { rootProject.file(it) }
// A mistyped path must not end in an unsigned release without a word.
require(namedSigningFile?.isFile != false) { "No signing file at $namedSigningFile" }
val signingFile = namedSigningFile ?: releaseDirectory.resolve("signing.properties")

if (signingFile.isFile) {
    val signing = Properties().apply { signingFile.inputStream().use { load(it) } }
    fun value(key: String): String =
        requireNotNull(signing.getProperty(key)?.takeIf { it.isNotBlank() }) { "$key is missing in $signingFile" }

    extensions.configure<ApplicationExtension> {
        val releaseSigning = signingConfigs.create("release") {
            storeFile = signingFile.parentFile.resolve(value("storeFile"))
            storePassword = value("storePassword")
            keyAlias = value("keyAlias")
            keyPassword = value("keyPassword")
        }
        buildTypes.getByName("release").signingConfig = releaseSigning
    }
}

play {
    // Internal testing only: taking a release further is a decision made in Play Console.
    track.set("internal")
    // Promotion does not look at `track`: without these it takes whichever track has releases.
    fromTrack.set("internal")
    promoteTrack.set("internal")
    defaultToAppBundles.set(true)
    // Without this file the plugin reads the variable ANDROID_PUBLISHER_CREDENTIALS.
    releaseDirectory.resolve("play-service-account.json").takeIf { it.isFile }?.let { serviceAccountCredentials.set(it) }
}

// Version 2.0 goes to Play without accounts, sync and sharing (#225).
val hasAccountFeatures = providers.gradleProperty("gradingscale.accountFeatures").orNull.toBoolean()
// `upload…Private…` are the tasks of internal app sharing.
tasks.matching { it.name.startsWith("publish") || (it.name.startsWith("upload") && "Private" in it.name) }.configureEach {
    val refused = hasAccountFeatures
    doFirst {
        require(!refused) { "Not published: this build has gradingscale.accountFeatures on" }
    }
}
