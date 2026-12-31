import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.google.gms.googleservices.GoogleServicesTask

// What tells a development build of the Android app from the published one (#374), so that both can be installed, and what
// the manifest has to know of the release switch.
val androidEnvironment = buildEnvironment()

extensions.configure<ApplicationExtension> {
    defaultConfig {
        manifestPlaceholders["appLabel"] = "@string/app_name"
        // Switches the Activity on which takes Google's answer (#279); verify<Variant>GoogleReturn looks at the result.
        manifestPlaceholders["accountFeatures"] = hasAccountFeatures().toString()
        if (androidEnvironment == BuildEnvironment.Development) {
            applicationIdSuffix = DEVELOPMENT_SUFFIX
            manifestPlaceholders["appLabel"] = "Grading Scale Dev"
        }
    }
}

if (androidEnvironment == BuildEnvironment.Development) {
    val published = libs.versions.androidApplicationId

    val writeDevelopmentGoogleServices = tasks.register<WriteGoogleServicesTask>("writeDevelopmentGoogleServices") {
        json.set(googleServicesJson(published) ?: placeholderGoogleServices(androidEnvironment.nameOf(published)))
        file.set(layout.buildDirectory.file("generated/googleServices/google-services.json"))
    }

    // The google-services plugin points its task at the production file while it registers it, in its own onVariants.
    // An action added before that would be overwritten, so this one waits until all variants are done.
    extensions.configure<ApplicationAndroidComponentsExtension> {
        onVariants { variant ->
            afterEvaluate {
                val name = "process${variant.name.replaceFirstChar(Char::uppercase)}GoogleServices"
                tasks.named<GoogleServicesTask>(name).configure {
                    googleServicesJsonFiles.set(writeDevelopmentGoogleServices.flatMap { it.file }.map { listOf(it.asFile) })
                }
            }
        }
    }
}
