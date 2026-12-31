import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension

// Google's answer comes back to an Activity which any web page can start (#279), so the manifest has it on only with
// the release switch (its placeholder is set in android-environment). Like the check of the backup rules this one hangs
// on assemble and bundle.
plugins {
    id("com.android.application")
}

extensions.configure<ApplicationAndroidComponentsExtension> {
    onVariants { variant ->
        val variantName = variant.name.replaceFirstChar(Char::uppercase)
        val verify = tasks.register<VerifyGoogleReturnTask>("verify${variantName}GoogleReturn") {
            group = "verification"
            description = "Checks that the Activity for Google's answer is on in the ${variant.name} build only with accounts."
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            accountFeatures.set(hasAccountFeatures())
        }
        tasks.matching { it.name == "assemble$variantName" || it.name == "bundle$variantName" }
            .configureEach { dependsOn(verify) }
    }
}
