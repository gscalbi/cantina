#!/usr/bin/env bash
# Saca una captura de cada pantalla de la app de iPhone en un simulador: normal, con letra grande y acostado.
# Necesita una Mac con Xcode 26 o más nuevo, JDK 21 y cantina.apiBaseUrl=http://localhost:8080 en
# ~/.gradle/gradle.properties. Uso: scripts/ios_screenshots.sh <carpeta>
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

test_app() {
  xcodebuild "$@" -quiet -project iosApp/iosApp.xcodeproj -scheme iosApp -destination "id=$device" \
    -derivedDataPath build/ios-screenshots -parallel-testing-enabled NO
}

# Carpeta, tamaño de letra del sistema y si va acostado.
take_screenshots() {
  echo "Pasada: $1"
  mkdir -p "$out/$1"
  start_server "$1"
  seed_customer
  xcrun simctl uninstall "$device" ar.com.cfbc.cantina
  xcrun simctl keychain "$device" reset
  xcrun simctl ui "$device" content_size "$2"
  TEST_RUNNER_SCREENSHOTS_DIR="$out/$1" TEST_RUNNER_SCREENSHOTS_LANDSCAPE=$3 test_app test-without-building
  stop_server
}

./gradlew :server:installDist
# Firmada para correr acá, sin cuenta de Apple: sin firma, el Keychain no guarda la sesión.
test_app build-for-testing ARCHS=arm64 CODE_SIGN_IDENTITY=- DEVELOPMENT_TEAM=

xcrun simctl bootstatus "$device" -b
xcrun simctl status_bar "$device" override --time 9:41 --batteryState charged --batteryLevel 100
take_screenshots normal large false
# Cerca del 200 %, como se prueba en Android.
take_screenshots letra-grande accessibility-large false
take_screenshots acostado large true
