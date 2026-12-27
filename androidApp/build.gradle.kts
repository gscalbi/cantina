plugins {
    alias(libs.plugins.cantina.android.application)
}

dependencies {
    implementation(libs.androidx.browser)
    implementation(projects.composeApp)
    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)

    // Muestra del sistema visual: existe solo en debug.
    debugImplementation(projects.core.designsystem)
    debugImplementation(libs.compose.foundation)
    debugImplementation(libs.compose.material3)
}
