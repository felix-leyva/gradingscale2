@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

plugins {
    id("multiplatform-plugin")
    id(libs2.plugins.kotlinxSerialization.get().pluginId)
}
kotlin {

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
            implementation(libs2.kstore)
            implementation(libs2.kotlinx.serialization)
            implementation(libs2.kotlinx.collections.immutable)
        }
        // Both keep the installation id in a file of java.nio
        val fileMarkerMain by creating {
            dependsOn(commonMain.get())
        }
        androidMain {
            dependsOn(fileMarkerMain)
            dependencies {
                implementation(libs2.kstore.file)
            }
        }
        jvmMain.get().dependsOn(fileMarkerMain)
        iosMain.dependencies {
            implementation(libs2.kstore.file)
        }
        jvmMain.dependencies {
            implementation(libs2.kstore.file)
            implementation(libs2.appdirs)
        }

        val wasmJsMain by getting {
            dependencies {
                // Use basic kstore without storage dependency for WasmJS
                implementation(libs2.kstore)
                implementation(project(":data:persistance:wasmjs-storage"))
            }
        }
    }
}
kotlin {
    androidLibrary {
        namespace = libs.versions.packagename + ".sharedprefs"
    }
}
