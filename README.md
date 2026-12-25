<img src="assets/escudo-cfbc.png" width="96" alt="Escudo del Conesa Foot Ball Club">

# Cantina CFBC

App para pedir comida a la cantina del [Conesa Foot Ball Club](https://www.cfbc.com.ar), con delivery y retiro en la sede.
Android e iOS desde un mismo código, con Kotlin Multiplatform y Compose Multiplatform.

**Estado:** base del proyecto. La app abre vacía; todavía no tiene pantallas.

## Correrlo en esta PC

Hace falta JDK 21 y el SDK de Android (`ANDROID_HOME`).

```sh
./gradlew :server:run                 # servidor en http://localhost:8080, con Postgres embebido y carta de ejemplo
./gradlew :androidApp:installDebug    # app en el emulador, que ve la PC en 10.0.2.2
./gradlew verifyAll                   # ktlint, detekt, lint, pruebas y APK debug: lo mismo que el CI en Linux
```

El puerto se cambia con `CANTINA_PORT` (`CANTINA_PORT=9090 ./gradlew :server:run`). La carta está en `GET /menu`. La base
vive en `server/build/postgres`: borrarla vuelve a empezar desde cero. La URL del servidor y el ID de cliente web de Google están en `gradle.properties`. Son públicos; se pueden
cambiar con `-P` o en `~/.gradle/gradle.properties`. iOS: abrir `iosApp/iosApp.xcodeproj` en Xcode.

- [Brief de diseño](design/BRIEF.md) y las tres propuestas en [`design/`](design)
- [Cómo se programa en este proyecto](docs/convenciones.md)
- [Guía para agentes y reviewers](AGENTS.md)

El escudo y el nombre pertenecen al Conesa Foot Ball Club y se usan con su autorización.
