@file:Suppress("UnstableApiUsage")

rootProject.name = "GradingScale2"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
        maven("https://packages.jetbrains.team/maven/p/firework/dev")
    }
}

dependencyResolutionManagement {
    versionCatalogs {
        create("libs2") {
            from(files("gradle/libs.versions.toml"))
        }
    }
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
        maven(url = "https://oss.sonatype.org/content/repositories/snapshots")
        maven("https://packages.jetbrains.team/maven/p/firework/dev")
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

include(":composeApp")
include(":androidApp")
include(":core:domain")
include(":core:usecases:api")
include(":core:usecases:impl")
include(":core:presentation")
include(":core:ui")
include(":feature:calculator:api")
include(":feature:calculator:impl")
include(":feature:importer:api")
include(":feature:importer:impl")
include(":feature:weightedcalculator:api")
include(":feature:weightedcalculator:impl")
include(":feature:gradescales:api")
include(":feature:gradescales:impl")
include(":feature:rubric:api")
include(":feature:rubric:impl")
include(":feature:classes:api")
include(":feature:classes:impl")
include(":data:network")
include(":data:authFirebase")
include(":data:persistance:sharedprefs")
include(":data:persistance:db")
include(":data:persistance:wasmjs-storage")
include(":data:diagnostics")
include(":tools:preview-renderer")

// Throwaway probe of spike S0 (issue #94). Removed before the pull request is opened.
include(":spike:s0")
project(":spike:s0").projectDir = file("spike/s0/probe")
