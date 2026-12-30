@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id(libs2.plugins.kotlinxSerialization.get().pluginId)
    id(libs2.plugins.gmazzoBuildConfig.get().pluginId)
}

kotlin {
    applyDefaultHierarchyTemplate()

    // Only configure web targets - no need for Android, iOS, JVM!
    js {
        browser()
    }

    wasmJs {
        nodejs()
        browser {
            testTask {
                enabled = false
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs2.kstore)
            implementation(libs2.kotlinx.serialization)
            implementation(libs2.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs2.kotlin.test)
            implementation(libs2.coroutines.test)
        }
    }
}

// Its own field, because this module depends on no other and so cannot see that of :core:domain.
buildConfig {
    className("StorageBuildConfig")
    packageName("de.felixlf.gradingscale2.storage")
    useKotlinOutput { internalVisibility = true }
    buildConfigField("Boolean", "IS_DEVELOPMENT", "${buildEnvironment() == BuildEnvironment.Development}")
}
