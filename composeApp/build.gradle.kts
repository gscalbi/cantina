plugins {
    alias(libs.plugins.cantina.cmp.application)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.data)
            implementation(projects.core.designsystem)
            implementation(projects.feature.auth.data)
            implementation(projects.feature.auth.presentation)
            implementation(projects.feature.kitchen.data)
            implementation(projects.feature.kitchen.presentation)
            implementation(projects.feature.menu.data)
            implementation(projects.feature.menu.presentation)
            implementation(projects.feature.menuedit.data)
            implementation(projects.feature.menuedit.presentation)
            implementation(libs.navigation.compose)
            implementation(libs.koin.core)
        }
    }
}
