@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

plugins {
    id("multiplatform-plugin")
    id(libs2.plugins.kotlinxSerialization.get().pluginId)
    id(libs2.plugins.gmazzoBuildConfig.get().pluginId)
    id(libs2.plugins.sentry.get().pluginId)
}

kotlin {
    applyDefaultHierarchyTemplate()

    wasmJs {
        browser {
            testTask {
                enabled = false
            }
        }
    }
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.domain)
        }

        val sentryAvailable by creating {
            dependsOn(commonMain.get())
            dependencies {
            }
        }

        androidMain {
            dependsOn(sentryAvailable)
        }

        val webMain by getting {
            dependencies {
                // Sentry is here an empty no-implementation
            }
        }
        iosMain {
            dependsOn(sentryAvailable)
        }
        jvmMain.get().dependsOn(sentryAvailable)
    }
}

kotlin {
    androidLibrary {
        namespace = libs.versions.packagename + ".diagnostics"
    }
}

buildConfig {
    buildConfigField(
        "SENTRY_DSN",
        // Development runs without crash reports; a release without them would go unnoticed.
        providers.environmentVariable("SENTRY_DSN").orNull
            ?: "".takeIf { buildEnvironment() == BuildEnvironment.Development }
            ?: throw NullPointerException("SENTRY_DSN environmental variable not set yet"),
    )
    // The release each platform reports to Sentry; iOS reads its own from the app bundle.
    val androidVersion = "${libs2.versions.versionName.get()}+${libs2.versions.versionCode.get()}"
    buildConfigField("ANDROID_RELEASE", "${libs2.versions.androidApplicationId.get()}@$androidVersion")
    buildConfigField("DESKTOP_RELEASE", "${libs2.versions.desktopPackageName.get()}@${libs2.versions.appVersion.get()}")
}
