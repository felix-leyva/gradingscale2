import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension

// Fails the app build when something lets app data into a system backup again. It hangs on assemble and bundle,
// because CI runs assembleDebug but not the unit tests of :androidApp.
plugins {
    id("com.android.application")
}

extensions.configure<ApplicationAndroidComponentsExtension> {
    onVariants { variant ->
        val variantName = variant.name.replaceFirstChar(Char::uppercase)
        val verify = tasks.register<VerifyBackupExclusionTask>("verify${variantName}BackupExclusion") {
            group = "verification"
            description = "Checks that no app data of the ${variant.name} build goes into a system backup or transfer."
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            fullBackupContent.set(layout.projectDirectory.file("src/main/res/xml/backup_rules.xml"))
            dataExtractionRules.set(layout.projectDirectory.file("src/main/res/xml/data_extraction_rules.xml"))
        }
        tasks.matching { it.name == "assemble$variantName" || it.name == "bundle$variantName" }
            .configureEach { dependsOn(verify) }
    }
}
