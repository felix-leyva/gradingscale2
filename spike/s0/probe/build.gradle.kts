@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

// Throwaway probe of spike S0 (issue #94). Removed before the pull request is opened.
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    id("multiplatform-lib")
    id(libs2.plugins.kotlinxSerialization.get().pluginId)
}

kotlin {
    androidLibrary {
        namespace = "de.felixlf.gradingscale2.spike.s0"
        withDeviceTestBuilder {}.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }

    wasmJs {
        browser {
            commonWebpackConfig { outputFileName = "s0.js" }
            testTask { enabled = false }
        }
        binaries.executable()
    }

    // The app's native SQLite driver needs the system library in a test binary.
    targets.withType<KotlinNativeTarget>().configureEach {
        binaries.all { linkerOpts("-lsqlite3") }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.data.persistance.db)
            implementation(project.dependencies.platform(libs2.koin.bom))
            implementation(libs2.koin.core)
            implementation(libs2.sqldelight.runtime)
            implementation(libs2.kotlinx.coroutines.core)
            implementation(libs2.kotlinx.serialization)
            implementation(libs2.ktor.client.core)
        }
        commonTest.dependencies {
            implementation(libs2.kotlin.test)
        }
        jvmMain.dependencies {
            implementation(libs2.ktor.client.okhttp)
            implementation(libs2.slf4j.simple)
        }
        androidMain.dependencies {
            implementation(libs2.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs2.ktor.client.darwin)
        }
        wasmJsMain.dependencies {
            implementation(libs2.ktor.client.js)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs2.kotlin.test)
            implementation(libs2.junit)
            implementation(libs2.androidx.test.junit)
            implementation("androidx.test:runner:1.7.0")
            implementation(libs2.koin.android)
        }
    }
}

tasks.withType<Test>().configureEach {
    // Belt and braces: even a driver factory without `gradingscale.db.dir` cannot reach the real database.
    environment("XDG_DATA_HOME", layout.buildDirectory.dir("s0/xdg-data").get().asFile.absolutePath)
}

// The rows a test prints are the measurement, on the simulator test task too, which is no `Test`.
tasks.withType<AbstractTestTask>().configureEach {
    testLogging { showStandardStreams = true }
    outputs.upToDateWhen { false }
}

/** The desktop agent runs for an hour beside the real-server check, so it gets a plain class path instead of Gradle. */
tasks.register<Sync>("s0JvmLibs") {
    from(configurations.named("jvmRuntimeClasspath"))
    from(tasks.named("jvmJar"))
    into(layout.buildDirectory.dir("s0/jvm-libs"))
}
