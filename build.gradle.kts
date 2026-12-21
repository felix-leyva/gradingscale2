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
}
