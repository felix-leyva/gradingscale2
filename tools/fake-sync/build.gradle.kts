plugins {
    id("kmp-library-pure")
}

kotlin {
    androidLibrary {
        namespace = libs.versions.packagename + ".sync.fake"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.domain)
        }
    }
}
