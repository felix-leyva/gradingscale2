plugins {
    id("kmp-compose-feature-impl")
    id(libs2.plugins.kotlinxSerialization.get().pluginId)
}

kotlin {
    androidLibrary {
        namespace = libs.versions.packagename + ".feature.rubric.impl"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.rubric.api)
            implementation(projects.core.domain)
            implementation(projects.core.usecases.api)
            implementation(projects.core.presentation)
            implementation(projects.core.ui)
            implementation(libs2.material3.adaptive)
            implementation(libs2.navigationevent.compose)
            implementation(libs2.kotlinx.serialization)
        }

        // The wizard's saved state is tested inside the same navigation entries as in the app
        jvmTest.dependencies {
            implementation(libs2.navigation3.ui)
            implementation(libs2.lifecycle.viewmodel.nav3)
        }
    }
}
