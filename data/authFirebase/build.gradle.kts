@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

import java.util.Properties

plugins {
    id("multiplatform-plugin")
    id(libs2.plugins.kotlinxSerialization.get().pluginId)
    id(libs2.plugins.gmazzoBuildConfig.get().pluginId)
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
        val firebaseAvailable by creating {
            dependsOn(commonMain.get())
            dependencies {
                implementation(libs2.firebase.auth)
            }
        }

        androidMain {
            dependsOn(firebaseAvailable)
            dependencies {
                // Workaround for https://github.com/GitLiveApp/firebase-kotlin-sdk/issues/356
                // BOM 34.x removed the -ktx artifacts; their APIs live in the base modules now
                implementation(project.dependencies.platform(libs2.firebase.bom))
                implementation(libs2.firebase.common.android)
                implementation(libs2.firebase.auth.android)
                // For the Task of Google's sign-in page
                implementation(libs2.kotlinx.coroutines.playServices)
                // For the request which removes a password
                implementation(libs2.kotlinx.serialization)
            }
        }

        commonMain.dependencies {
            implementation(projects.core.domain)
            implementation(libs2.napier)
            implementation(libs2.kotlinx.collections.immutable)
        }

        val wasmJsMain by getting {
            // WasmJS now has its own Firebase implementation using JS interop
            dependencies {
                // Uses Firebase loaded via CDN in index.html
            }
        }
        iosMain {
            dependsOn(firebaseAvailable)
        }
        jvmMain.dependencies {
            implementation(libs2.appdirs)
            implementation(libs2.jna.platform)
            implementation(libs2.kotlinx.serialization)
            implementation(libs2.ktor.client.core)
            implementation(libs2.ktor.client.okhttp)
        }
        jvmTest.dependencies {
            implementation(libs2.ktor.client.test)
        }
    }
}

kotlin {
    androidLibrary {
        namespace = libs.versions.packagename + ".authfirebase"
    }
}

// NativeAuthAccessorTest reads them: without this a change there leaves the test up to date.
tasks.withType<Test>().matching { it.name == "jvmTest" }.configureEach {
    inputs.files(fileTree("src/androidMain"), fileTree("src/iosMain"))
        .withPropertyName("nativeAuthSources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

// Generate Firebase constants for the JVM build which does not has a plugin to generate the configuration
// Using the extension function from build-logic for better encapsulation
configureFirebaseBuildConfig()

// Address of our web deployment, whose sign-in page desktop uses for Google (#105). Empty: no Google button there.
buildConfig {
    val localProperties = Properties().apply {
        val file = rootDir.resolve("local.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }
    val webAppUrl = localProperties.getProperty("GRADINGSCALE_WEB_APP_URL") ?: ""

    buildConfigField("String", "WEB_APP_URL", "\"$webAppUrl\"")
}
