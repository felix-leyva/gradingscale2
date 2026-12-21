plugins {
    id("kmp-compose-feature-impl")
}

kotlin {
    androidLibrary {
        namespace = libs.versions.packagename + ".feature.classes.impl"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.classes.api)
            implementation(projects.core.domain)
            implementation(projects.core.usecases.api)
            implementation(projects.core.presentation)
            implementation(projects.core.ui)
            implementation(libs2.material3.adaptive)
            implementation(libs2.navigationevent.compose)
        }
    }
}
