# Ver la app de iPhone sin una Mac

El flujo [Capturas de iPhone](../.github/workflows/ios-screenshots.yml) compila la app en una Mac de GitHub, levanta el
servidor con la carta de ejemplo y recorre la app como cliente y como cantina en un simulador con iOS 26 o más nuevo.
Guarda una captura por pantalla en tres carpetas: `normal`, `letra-grande` (la mayor de iOS) y `acostado`. Al final prueba
la barra de abajo con Reducir transparencia: toca cada destino, vuelve y deja las capturas en `transparencia-reducida`.

## Lanzarlo

Corre solo en los PRs que tocan `iosApp/`, algún `iosMain`, el guion o el flujo. Para cualquier otra rama:

```sh
gh workflow run ios-screenshots.yml --ref <rama>
```

## Bajar las capturas

```sh
gh run list --workflow ios-screenshots.yml --branch <rama>   # el número está en la columna ID
gh run download <ID> --name capturas-iphone --dir capturas-iphone
```

Quedan 14 días. Si el recorrido se corta, la carpeta de esa pasada trae `error.png` y `error.txt`, con lo que había en
pantalla, y `servidor.log`.

## Sumar una pantalla

Es una línea en [`Screens.swift`](../iosApp/iosAppUITests/Screens.swift): el nombre, lo que se toca para llegar desde la
anterior y un texto que esté en la pantalla cuando terminó de cargar.

```swift
Screen("cuenta", tap: ["Cuenta"], shows: "Ana Pérez"),
```

Los textos son los que lee VoiceOver, enteros o por donde empiezan. Si lo que se toca no está a la vista, el recorrido
desplaza la pantalla hasta encontrarlo; con `scrolls: true` la desplaza siempre, antes de capturar. El nombre, la dirección y el teléfono del cliente se cargan en
[`ios_screenshots.sh`](../scripts/ios_screenshots.sh), y cada pasada empieza con la base vacía.

## En una Mac

Con la URL del servidor en `~/.gradle/gradle.properties`, como explica el [README](../README.md#iphone), y el puerto 8080
libre:

```sh
./gradlew :server:installDist
xcodebuild build-for-testing -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination 'generic/platform=iOS Simulator' -derivedDataPath build/ios-screenshots ARCHS=arm64 CODE_SIGN_IDENTITY=-
scripts/ios_screenshots.sh capturas-iphone
```

La app habla por `http` solo con `localhost` y solo en Debug: lo permite un paso de la compilación, que no está en
Release.
