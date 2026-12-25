plugins {
    alias(libs.plugins.cantina.cmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.domain)
            implementation(libs.lifecycle.runtime.compose)
        }
    }
}

compose.resources {
    packageOfResClass = "ar.com.cfbc.cantina.core.presentation.generated.resources"
}
