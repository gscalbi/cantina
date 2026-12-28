plugins {
    alias(libs.plugins.cantina.kmp.jvm.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.domain)
        }
    }
}
