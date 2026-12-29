import com.android.build.api.dsl.ApplicationExtension
import java.util.Properties

// Release signing and upload to Play's internal testing track (#259, #307). Credentials stay outside the repository,
// which is public. Signing resolves in priority order: -Pgradingscale.signingFile, ANDROID_* environment variables,
// then ~/.config/gradingscale2/release/signing.properties. Without any of them a release is built unsigned.
plugins {
    id("com.android.application")
    id("com.github.triplet.play")
}

val releaseDirectory = File(System.getProperty("user.home"), ".config/gradingscale2/release")
val namedSigningFile = providers.gradleProperty("gradingscale.signingFile").orNull?.let { rootProject.file(it) }
// A mistyped path must not end in an unsigned release without a word.
require(namedSigningFile?.isFile != false) { "No signing file at $namedSigningFile" }

val envKeystorePath = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull?.takeIf { it.isNotBlank() }
val envKeystorePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull?.takeIf { it.isNotBlank() }
val envKeyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull?.takeIf { it.isNotBlank() }
val envKeyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull?.takeIf { it.isNotBlank() }
val envSigningValues = mapOf(
    "ANDROID_KEYSTORE_PATH" to envKeystorePath,
    "ANDROID_KEYSTORE_PASSWORD" to envKeystorePassword,
    "ANDROID_KEY_ALIAS" to envKeyAlias,
    "ANDROID_KEY_PASSWORD" to envKeyPassword,
)
val hasAnyEnvSigning = envSigningValues.values.any { it != null }
val defaultSigningFile = releaseDirectory.resolve("signing.properties")

data class ReleaseSigningValues(
    val storeFile: File,
    val storePassword: String,
    val keyAlias: String,
    val keyPassword: String,
)

fun loadSigningFromFile(signingFile: File): ReleaseSigningValues {
    val signing = Properties().apply { signingFile.inputStream().use { load(it) } }
    fun value(key: String): String =
        requireNotNull(signing.getProperty(key)?.takeIf { it.isNotBlank() }) { "$key is missing in $signingFile" }
    return ReleaseSigningValues(
        storeFile = signingFile.parentFile.resolve(value("storeFile")),
        storePassword = value("storePassword"),
        keyAlias = value("keyAlias"),
        keyPassword = value("keyPassword"),
    )
}

val resolvedSigning: ReleaseSigningValues? = when {
    namedSigningFile != null -> loadSigningFromFile(namedSigningFile)
    hasAnyEnvSigning -> {
        val missing = envSigningValues.filterValues { it == null }.keys
        require(missing.isEmpty()) { "Incomplete signing environment variables; missing: ${missing.joinToString()}" }
        val keystoreFile = File(checkNotNull(envKeystorePath))
        require(keystoreFile.isFile) { "ANDROID_KEYSTORE_PATH does not point to a file: $keystoreFile" }
        ReleaseSigningValues(
            storeFile = keystoreFile,
            storePassword = checkNotNull(envKeystorePassword),
            keyAlias = checkNotNull(envKeyAlias),
            keyPassword = checkNotNull(envKeyPassword),
        )
    }
    defaultSigningFile.isFile -> loadSigningFromFile(defaultSigningFile)
    else -> null
}

if (resolvedSigning != null) {
    extensions.configure<ApplicationExtension> {
        val releaseSigning = signingConfigs.create("release") {
            storeFile = resolvedSigning.storeFile
            storePassword = resolvedSigning.storePassword
            keyAlias = resolvedSigning.keyAlias
            keyPassword = resolvedSigning.keyPassword
        }
        buildTypes.getByName("release").signingConfig = releaseSigning
    }
}

val localBaseUrl = run {
    val file = rootProject.file("local.properties")
    if (!file.isFile) {
        null
    } else {
        Properties().apply { file.inputStream().use { load(it) } }.getProperty("GRADINGSCALE_BASE_URL")
    }
}
val resolvedBaseUrl = providers.environmentVariable("GRADINGSCALE_BASE_URL").orNull?.takeIf { it.isNotBlank() }
    ?: localBaseUrl?.takeIf { it.isNotBlank() }

play {
    // Internal testing only: taking a release further is a decision made in Play Console.
    track.set("internal")
    // Promotion does not look at `track`: without these it takes whichever track has releases.
    fromTrack.set("internal")
    promoteTrack.set("internal")
    defaultToAppBundles.set(true)
    // Prefer local file; otherwise accept ANDROID_PUBLISHER_CREDENTIALS as a file path (GitLab file var) or raw JSON.
    val localCredentials = releaseDirectory.resolve("play-service-account.json").takeIf { it.isFile }
    val envCredentialsFile = providers.environmentVariable("ANDROID_PUBLISHER_CREDENTIALS").orNull
        ?.takeIf { it.isNotBlank() && !it.trimStart().startsWith("{") }
        ?.let { File(it) }
        ?.takeIf { it.isFile }
    (localCredentials ?: envCredentialsFile)?.let { serviceAccountCredentials.set(it) }
}

// Version 2.0 goes to Play without accounts, sync and sharing (#225), and publishing must be signed with a base URL.
val hasAccountFeatures = providers.gradleProperty("gradingscale.accountFeatures").orNull.toBoolean()
val missingReleaseSigning = resolvedSigning == null
val missingBaseUrl = resolvedBaseUrl == null
// `upload…Private…` are the tasks of internal app sharing.
tasks.matching { it.name.startsWith("publish") || (it.name.startsWith("upload") && "Private" in it.name) }.configureEach {
    val refused = hasAccountFeatures
    val unsigned = missingReleaseSigning
    val noBaseUrl = missingBaseUrl
    doFirst {
        require(!refused) { "Not published: this build has gradingscale.accountFeatures on" }
        require(!unsigned) {
            "Not published: release signing is not configured (set -Pgradingscale.signingFile, ANDROID_KEYSTORE_* env vars, or ~/.config/gradingscale2/release/signing.properties)"
        }
        require(!noBaseUrl) { "Not published: GRADINGSCALE_BASE_URL is not set in environment or local.properties" }
    }
}
