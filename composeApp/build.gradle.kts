plugins {
    alias(libs.plugins.cantina.cmp.application)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.data)
            implementation(projects.core.designsystem)
            implementation(libs.koin.core)
        }
    }
}
