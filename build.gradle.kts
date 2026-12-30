import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
    id("sonarqube-base")
    id("org.jlleitschuh.gradle.ktlint") version "12.2.0"
    alias(libs2.plugins.kover)
}

dependencies {
    kover(project(":core:domain"))
    kover(project(":core:sync"))
    kover(project(":core:usecases:api"))
    kover(project(":core:usecases:impl"))
    kover(project(":core:presentation"))
    kover(project(":core:ui"))
    kover(project(":feature:calculator:api"))
    kover(project(":feature:calculator:impl"))
    kover(project(":feature:importer:api"))
    kover(project(":feature:importer:impl"))
    kover(project(":feature:weightedcalculator:api"))
    kover(project(":feature:weightedcalculator:impl"))
    kover(project(":feature:gradescales:api"))
    kover(project(":feature:gradescales:impl"))
    kover(project(":feature:rubric:api"))
    kover(project(":feature:rubric:impl"))
    kover(project(":feature:classes:api"))
    kover(project(":feature:classes:impl"))
    kover(project(":feature:account:api"))
    kover(project(":feature:account:impl"))
    kover(project(":feature:sharing:api"))
    kover(project(":feature:sharing:impl"))
    kover(project(":feature:export:api"))
    kover(project(":feature:export:impl"))
    kover(project(":feature:settings:api"))
    kover(project(":feature:settings:impl"))
    kover(project(":data:network"))
    kover(project(":data:persistance:db"))
    kover(project(":composeApp"))
}

kover {
    reports {
        filters {
            excludes {
                classes(
                    "*ComposableSingletons*",
                    "*$\$serializer",
                    "*.BuildConfig",
                )
                packages(
                    "gradingscale2.composeapp.generated.resources",
                    "de.felixlf.gradingscale2.core.ui.resources",
                )
            }
        }
    }
}

val testFonts = layout.projectDirectory.dir("gradle/test-fonts")

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    apply(plugin = "org.jetbrains.kotlinx.kover")

    ktlint {
        version.set("0.50.0")
        android.set(true)
        outputToConsole.set(true)
        ignoreFailures.set(true)
        enableExperimentalRules.set(true)
    }
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions {
            (this as? KotlinJvmCompilerOptions)?.jvmTarget?.set(JvmTarget.fromTarget(libs2.versions.java.get()))
            optIn.addAll("kotlin.RequiresOptIn")
            freeCompilerArgs.addAll("-opt-in=kotlin.uuid.ExperimentalUuidApi", "-Xexpect-actual-classes")
        }
    }
    // Tests look texts up in English, which is what the string resources give only on an English JVM.
    tasks.withType<Test>().configureEach {
        systemProperty("user.language", "en")
        systemProperty("user.country", "US")
        // Linux tests draw with the fonts of the repository, not with those of the computer (#385).
        inputs.dir(testFonts).withPropertyName("testFonts").withPathSensitivity(PathSensitivity.RELATIVE)
        val fontConfig = testFonts.file("fonts.conf").asFile.path
        // Not during configuration: that would store the whole environment in the configuration cache.
        doFirst { (this as Test).environment("FONTCONFIG_FILE", fontConfig) }
    }
}

// The web database driver pins sqlite-wasm 3.53.0, whose opfs-sahpool VFS never rolls back a hot journal (a tab closed
// while writing corrupts the database). 3.54 fixes it; 3.55 is not bundled correctly (its index.mjs imports files that
// webpack does not copy next to the driver's worker). After a change: kotlinWasmUpgradeYarnLock, and test in a browser.
plugins.withType<org.jetbrains.kotlin.gradle.targets.wasm.yarn.WasmYarnPlugin> {
    extensions.configure<org.jetbrains.kotlin.gradle.targets.wasm.yarn.WasmYarnRootExtension> {
        resolution("@sqlite.org/sqlite-wasm", "3.54.1-build1")
    }
}
