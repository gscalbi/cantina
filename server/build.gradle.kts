plugins {
    alias(libs.plugins.cantina.jvm.application)
    alias(libs.plugins.kotlinSerialization)
}

application {
    mainClass.set("ar.com.cfbc.cantina.server.ApplicationKt")
}

tasks.named<JavaExec>("run") {
    // Con configuration cache, `run` repite el entorno de la primera vez: sin esto, un CANTINA_DEV_LOGIN viejo seguiría
    // activo. Leídas acá, las variables son entradas y un cambio recalcula la tarea. Vacía es lo mismo que no definida.
    listOf("CANTINA_PORT", "CANTINA_PRODUCTION", "CANTINA_DEV_LOGIN", "CANTINA_STAFF_EMAILS").forEach { name ->
        environment(name, providers.environmentVariable(name).getOrElse(""))
    }
    // Sin variable, acepta los ID tokens que pide la app local: la audiencia de `cantina.googleWebClientId`.
    environment(
        "CANTINA_GOOGLE_CLIENT_ID",
        providers
            .environmentVariable("CANTINA_GOOGLE_CLIENT_ID")
            .orElse(providers.gradleProperty("cantina.googleWebClientId"))
            .get(),
    )
}

dependencies {
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.server.auth)
    implementation(libs.nimbus.jose.jwt)
    implementation(libs.flyway.core)
    runtimeOnly(libs.flyway.postgresql)
    implementation(libs.embedded.postgres)
    implementation(libs.logback.classic)
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.ktor.client.content.negotiation)
}
