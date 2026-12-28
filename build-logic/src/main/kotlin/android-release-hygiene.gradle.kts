import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension

// Fails release builds if ui-tooling (PreviewActivity) leaks back into the merged manifest.
plugins {
    id("com.android.application")
}

extensions.configure<ApplicationAndroidComponentsExtension> {
    onVariants(selector().withBuildType("release")) { variant ->
        val variantName = variant.name.replaceFirstChar(Char::uppercase)
        val verify = tasks.register<VerifyReleaseManifestTask>("verify${variantName}NoDevTools") {
            group = "verification"
            description = "Checks that no preview/tooling components enter the ${variant.name} manifest."
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
        }
        tasks.matching { it.name == "assemble$variantName" || it.name == "bundle$variantName" }
            .configureEach { dependsOn(verify) }
    }
}
