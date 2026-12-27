import java.util.Properties

plugins {
    alias(libs.plugins.cantina.android.application)
}

// La configuración de Firebase sale de local.properties, que git ignora. Sin ella la app no habla de avisos.
val localProperties =
    Properties().apply {
        providers
            .fileContents(rootProject.layout.projectDirectory.file("local.properties"))
            .asText
            .orNull
            ?.let { load(it.reader()) }
    }
val firebaseSettings =
    mapOf(
        "google_app_id" to "cantina.firebase.appId",
        "google_api_key" to "cantina.firebase.apiKey",
        "gcm_defaultSenderId" to "cantina.firebase.senderId",
        "project_id" to "cantina.firebase.projectId",
    ).mapValues { (_, property) -> localProperties.getProperty(property).orEmpty() }

android {
    if (firebaseSettings.values.all { it.isNotBlank() }) {
        buildFeatures.resValues = true
        // Con estos recursos Firebase se inicia solo, como con google-services.json.
        firebaseSettings.forEach { (name, value) -> defaultConfig.resValue("string", name, value) }
    }
}

dependencies {
    implementation(libs.androidx.browser)
    implementation(libs.firebase.messaging)
    implementation(projects.composeApp)
    implementation(projects.core.data)
    implementation(projects.core.domain)
    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)

    // Muestra del sistema visual: existe solo en debug.
    debugImplementation(projects.core.designsystem)
    debugImplementation(libs.compose.foundation)
    debugImplementation(libs.compose.material3)
}
