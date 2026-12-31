@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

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
                // Google's page in a tab over the app
                implementation(libs2.androidx.browser)
                // For the Tasks of the Firebase SDK
                implementation(libs2.kotlinx.coroutines.playServices)
                // For the request which removes a password, and to read Google's token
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

// NativeAuthAccessorTest and AccountServiceGuardTest read them: without this a change there leaves the test up to date.
tasks.withType<Test>().matching { it.name == "jvmTest" }.configureEach {
    inputs.files(fileTree("src/androidMain"), fileTree("src/iosMain"), fileTree("src/wasmJsMain"))
        .withPropertyName("nativeAuthSources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

// The cases for Google's answers, which the pages of the web app run too.
tasks.withType<Test>().matching { it.name == "testAndroidHostTest" }.configureEach {
    val googleAnswers = rootProject.layout.projectDirectory.file("composeApp/web-tests/google-answers.json").asFile
    inputs.file(googleAnswers).withPropertyName("googleAnswers").withPathSensitivity(PathSensitivity.NONE)
    systemProperty("gradingscale.googleAnswers", googleAnswers.path)
}

// Generate Firebase constants for the JVM build which does not has a plugin to generate the configuration
// Using the extension function from build-logic for better encapsulation
configureFirebaseBuildConfig(libs2.versions.androidApplicationId.get())

// Address of our web deployment, whose pages desktop (#105) and Android (#279) use for Google. Empty: no Google button there.
buildConfig {
    val values = environmentValues()
    buildConfigField("String", "WEB_APP_URL", "\"${values.webAppUrl}\"")
    // Without an explicit type the plugin escapes the text: an address may contain a "$".
    buildConfigField("TEST_ACCOUNTS", values.testAccounts)
}
