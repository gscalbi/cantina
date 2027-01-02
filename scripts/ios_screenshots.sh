#!/usr/bin/env bash
# Saca una captura de cada pantalla de la app de iPhone en un simulador: normal, con letra grande y acostado. Después
# prueba la barra de abajo con Reducir transparencia.
# Antes hay que compilar el servidor y la app, como explica docs/capturas-ios.md. Uso: scripts/ios_screenshots.sh <carpeta>
set -euo pipefail
mkdir -p "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")/.."
root=$PWD
url=http://localhost:8080
work=$(mktemp -d)
server=

stop_server() {
  if [ -n "$server" ]; then
    kill "$server" && wait "$server" || true
    server=
  fi
}
trap stop_server EXIT

# La base nace vacía en cada pasada: el primer pedido siempre es el 1.
start_server() {
  mkdir "$work/$1"
  (
    cd "$work/$1"
    CANTINA_SAMPLE_MENU=true CANTINA_DEV_LOGIN=true \
      exec "$root/server/build/install/server/bin/server" > "$out/$1/servidor.log" 2>&1
  ) &
  server=$!
  for _ in {1..90}; do
    if curl -fsS "$url/health" > /dev/null 2>&1; then return; fi
    kill -0 "$server" || break
    sleep 1
  done
  cat "$out/$1/servidor.log"
  return 1
}

send() {
  curl -fsS -X "$1" "$url$2" -H 'Content-Type: application/json' -H "Authorization: Bearer ${token:-}" -d "$3"
}

seed_customer() {
  token=$(send POST /auth/dev '{"account":"customer"}' | jq -r .accessToken)
  {
    send PUT /me/name '{"firstName":"Ana","lastName":"Pérez"}'
    send POST /me/addresses '{"label":"Casa","street":"San Martín 124"}'
    send POST /me/phones '{"label":"Mi celular","number":"0000000000"}'
  } > /dev/null
}

# El iPhone 17 con el iOS más nuevo que conoce este Xcode, desde el 26.
sdk=$(xcrun --sdk iphonesimulator --show-sdk-version)
device=$(xcrun simctl list devices available -j | jq -r --arg sdk "$sdk" '
  def version: split("[.-]"; "") | map(tonumber)[:2];
  [.devices | to_entries[] | (.key | capture("iOS-(?<os>[0-9]+-[0-9]+)").os | version) as $os | .value[]
    | select(.name == "iPhone 17" and $os >= [26] and $os <= ($sdk | version)) | {$os, udid}]
  | max_by(.os).udid // empty')
if [ -z "$device" ]; then
  echo "No hay un iPhone 17 con iOS 26 o más nuevo para este Xcode:"
  xcrun simctl list devices available
  exit 1
fi

# Carpeta, tamaño de letra del sistema, si va acostado y qué recorrido de ScreenshotTests.
take_screenshots() {
  echo "Pasada: $1"
  mkdir -p "$out/$1"
  start_server "$1"
  seed_customer
  xcrun simctl uninstall "$device" ar.com.cfbc.cantina
  xcrun simctl keychain "$device" reset
  xcrun simctl ui "$device" content_size "$2"
  TEST_RUNNER_SCREENSHOTS_DIR="$out/$1" TEST_RUNNER_SCREENSHOTS_LANDSCAPE=$3 \
    xcodebuild test-without-building -project iosApp/iosApp.xcodeproj -scheme iosApp -destination "id=$device" \
    -derivedDataPath build/ios-screenshots -parallel-testing-enabled NO \
    -only-testing:"iosAppUITests/ScreenshotTests/$4"
  stop_server
}

xcrun simctl bootstatus "$device" -b > /dev/null
xcrun simctl status_bar "$device" override --time 9:41 --batteryState charged --batteryLevel 100
take_screenshots normal large false testScreens
# La más grande que deja elegir iOS.
take_screenshots letra-grande accessibility-extra-extra-extra-large false testScreens
take_screenshots acostado large true testScreens
# El simulador guarda la pantalla siempre parada.
sips --rotate 270 "$out/acostado"/*.png > /dev/null

# Ajustes › Accesibilidad › Reducir transparencia. El sistema lo lee al prender.
xcrun simctl spawn "$device" defaults write com.apple.Accessibility EnhancedBackgroundContrastEnabled -bool true
xcrun simctl shutdown "$device"
xcrun simctl bootstatus "$device" -b > /dev/null
take_screenshots transparencia-reducida large false testTabBar
xcrun simctl spawn "$device" defaults delete com.apple.Accessibility EnhancedBackgroundContrastEnabled
