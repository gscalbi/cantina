<img src="assets/escudo-cfbc.png" width="96" alt="Escudo del Conesa Foot Ball Club">

# Cantina CFBC

App para pedir comida a la cantina del [Conesa Foot Ball Club](https://www.cfbc.com.ar), con delivery y retiro en la sede.
Android e iOS desde un mismo código, con Kotlin Multiplatform y Compose Multiplatform.

**Estado:** el vecino arma y sigue su pedido en efectivo; la cantina lo recibe, avanza o rechaza desde la misma app.

## Preparar una PC desde cero

Instalá Git, JDK 21, Python 3 y Android Studio con el SDK de Android, Platform Tools y un emulador x86_64 con API 28 o
superior. Para la prueba automática creá un dispositivo virtual API 28 con tamaño y letra predeterminados desde Device
Manager. Definí `JAVA_HOME` y `ANDROID_HOME` y agregá
`$ANDROID_HOME/platform-tools` al `PATH`. En Windows, el SDK suele estar en `%LOCALAPPDATA%\Android\Sdk`. El wrapper de
Gradle descarga la versión necesaria; no hace falta instalar Gradle ni PostgreSQL.

Cloná el repositorio, abrí una terminal en la carpeta y arrancá el emulador desde Android Studio. Elegí un emulador
dedicado a la prueba: se borran los datos y se desinstala la app de Cantina en ese dispositivo. `adb devices` muestra
su serie. En PowerShell, por ejemplo:

```powershell
git clone https://github.com/gscalbi/cantina.git
cd cantina
$env:JAVA_HOME = 'C:\ruta\al\jdk-21'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:PATH = "$env:ANDROID_HOME\platform-tools;$env:PATH"
adb devices
$env:ANDROID_SERIAL = 'emulator-5554'  # reemplazar por la serie del emulador dedicado
python scripts/e2e.py
```

El comando compila e instala la APK debug, levanta un servidor real con ingreso de desarrollo y una base de ejemplo
aislada, conecta el emulador y recorre pedido, cantina y carta. Termina con `OK` o un error y cierra sus recursos.
En macOS o Linux usá `export JAVA_HOME=... ANDROID_HOME=... ANDROID_SERIAL=...` y `python3 scripts/e2e.py`.
La primera ejecución descarga dependencias y puede tardar varios minutos.

## Correrlo manualmente

Con el emulador iniciado, en dos terminales:

```sh
CANTINA_DEV_LOGIN=true ./gradlew :server:run # servidor en http://localhost:8080, con carta de ejemplo
./gradlew :androidApp:installDebug    # app en el emulador, que ve la PC en 10.0.2.2
```

En PowerShell, definí `$env:CANTINA_DEV_LOGIN='true'` antes de `./gradlew :server:run`. En Android 17, concedé acceso
a la red local: `adb -s <serie> shell pm grant ar.com.cfbc.cantina android.permission.ACCESS_LOCAL_NETWORK`.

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
