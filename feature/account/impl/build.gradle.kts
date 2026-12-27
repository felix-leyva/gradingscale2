plugins {
    id("kmp-compose-feature-impl")
}

kotlin {
    androidLibrary {
        namespace = libs.versions.packagename + ".feature.account.impl"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.usecases.api)
            implementation(projects.feature.account.api)
            implementation(projects.core.domain)
            implementation(projects.core.presentation)
            implementation(projects.core.ui)
        }
    }
}
