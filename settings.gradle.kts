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
include(":core:sync")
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
include(":feature:account:api")
include(":feature:account:impl")
include(":feature:sharing:api")
include(":feature:sharing:impl")
include(":feature:export:api")
include(":feature:export:impl")
include(":feature:settings:api")
include(":feature:settings:impl")
include(":data:network")
include(":data:authFirebase")
include(":data:persistance:sharedprefs")
include(":data:persistance:db")
include(":data:persistance:wasmjs-storage")
include(":data:diagnostics")
include(":tools:preview-renderer")
include(":tools:fake-sync")
