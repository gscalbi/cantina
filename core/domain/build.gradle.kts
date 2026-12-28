plugins {
    alias(libs.plugins.cantina.kmp.jvm.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
        }
    }
}
