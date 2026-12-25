<img src="assets/escudo-cfbc.png" width="96" alt="Escudo del Conesa Foot Ball Club">

# Cantina CFBC

App para pedir comida a la cantina del [Conesa Foot Ball Club](https://www.cfbc.com.ar), con delivery y retiro en la sede.
Android e iOS desde un mismo código, con Kotlin Multiplatform y Compose Multiplatform.

**Estado:** el vecino arma el pedido, ingresa, lo confirma en efectivo (delivery o retiro, con vuelto) y lo sigue hasta que se entrega o se rechaza. La pantalla de la cantina para recibirlo viene aparte.

## Correrlo en esta PC

Hace falta JDK 21 y el SDK de Android (`ANDROID_HOME`).

```sh
./gradlew :server:run                 # servidor en http://localhost:8080, con Postgres embebido y carta de ejemplo
./gradlew :androidApp:installDebug    # app en el emulador, que ve la PC en 10.0.2.2
```

En un emulador con Android 17, la primera vez hay que permitirle a la app el acceso a la red local (si no, la carta nunca carga):
`adb shell pm grant ar.com.cfbc.cantina android.permission.ACCESS_LOCAL_NETWORK`.

```sh
./gradlew verifyAll                   # ktlint, detekt, lint, pruebas, código de iOS y APK debug: lo mismo que el CI de cada PR
```

El puerto se cambia con `CANTINA_PORT` (`CANTINA_PORT=9090 ./gradlew :server:run`). La carta está en `GET /menu`. La base
vive en `server/build/postgres`: borrarla vuelve a empezar desde cero. La URL del servidor y el ID de cliente web de Google están en `gradle.properties`. Son públicos; se pueden
cambiar con `-P` o en `~/.gradle/gradle.properties`. iOS: abrir `iosApp/iosApp.xcodeproj` en Xcode.
El framework de iOS y sus pruebas en simulador corren en una Mac al integrar a `main` ([`ios.yml`](.github/workflows/ios.yml)).

Ingreso en el servidor, con variables de entorno:

| Variable | Qué hace |
|---|---|
| `CANTINA_STAFF_EMAILS` | Correos con rol cantina, separados por comas. Valen solo cuentas de Gmail o de Google Workspace del mismo dominio. |
| `CANTINA_DEV_LOGIN=true` | Habilita `POST /auth/dev` con `{"account":"customer"}` o `{"account":"staff"}`, sin Google. Sin la bandera, esas sesiones dejan de valer. |
| `CANTINA_PRODUCTION=true` | Modo producción: exige `CANTINA_GOOGLE_CLIENT_ID` y no arranca con `CANTINA_DEV_LOGIN`. |
| `CANTINA_GOOGLE_CLIENT_ID` | Audiencia de los ID tokens. `:server:run` usa `cantina.googleWebClientId` si no está. |

La app debug ofrece además ingresar con las dos cuentas de desarrollo; para que funcionen, el servidor tiene que correr con
`CANTINA_DEV_LOGIN=true ./gradlew :server:run`. La sesión queda cifrada en el teléfono (Android Keystore, Keychain en iOS).

La app pide un nonce (`POST /auth/nonce`), lo pasa a Google y manda el ID token a `POST /auth/google`. Recibe un acceso de
15 minutos y una renovación de un solo uso para `POST /auth/refresh`: reutilizar una vieja cierra la sesión.

- [Brief de diseño](design/BRIEF.md) y las tres propuestas en [`design/`](design)
- [Cómo se programa en este proyecto](docs/convenciones.md)
- [Guía para agentes y reviewers](AGENTS.md)

El escudo y el nombre pertenecen al Conesa Foot Ball Club y se usan con su autorización.
