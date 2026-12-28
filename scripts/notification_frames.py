#!/usr/bin/env python3
"""Vuelve a generar los cuadros de la notificación de Android desde las escenas de la app (OrderScene.kt).

Pide un emulador con Android 11 o más nuevo en ANDROID_SERIAL. Instala la app debug y reemplaza en androidApp los
recursos `notification_*` generados. Los recortes y los tiempos están en NotificationFramesActivity.kt.
"""
import io
import os
import pathlib
import shutil
import subprocess
import sys
import tarfile
import time

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "androidApp" / "src" / "main" / "res"
PACKAGE = "ar.com.cfbc.cantina"
SERIAL = os.environ.get("ANDROID_SERIAL")
if not SERIAL:
    sys.exit("Definí ANDROID_SERIAL con un emulador con Android 11 o más nuevo.")
sdk = os.environ.get("ANDROID_HOME")
ADB = [str(pathlib.Path(sdk) / "platform-tools" / "adb") if sdk else "adb", "-s", SERIAL]


def adb(*args):
    return subprocess.run([*ADB, *args], check=True, stdout=subprocess.PIPE).stdout


def main():
    gradle = str(ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew"))
    subprocess.run([gradle, ":androidApp:assembleDebug"], check=True, cwd=ROOT)
    adb("install", "-r", str(ROOT / "androidApp/build/outputs/apk/debug/androidApp-debug.apk"))
    adb("shell", "run-as", PACKAGE, "rm", "-rf", "files/notification_frames")
    adb("shell", "am", "start", "-W", "-n", f"{PACKAGE}/.NotificationFramesActivity")
    deadline = time.monotonic() + 120
    while b"done" not in adb("shell", f"run-as {PACKAGE} ls files/notification_frames 2>/dev/null || true"):
        if time.monotonic() > deadline:
            sys.exit("La app no terminó de exportar los cuadros.")
        time.sleep(1)
    archive = adb("exec-out", "run-as", PACKAGE, "tar", "-c", "-C", "files/notification_frames",
                  "drawable-nodpi", "values")
    for old in (RES / "drawable-nodpi").glob("notification_*.webp"):
        old.unlink()
    count = 0
    with tarfile.open(fileobj=io.BytesIO(archive)) as tar:
        for member in tar.getmembers():
            if not member.isfile():
                continue
            target = RES / member.name
            target.parent.mkdir(exist_ok=True)
            with tar.extractfile(member) as source, target.open("wb") as output:
                shutil.copyfileobj(source, output)
            count += member.name.endswith(".webp")
    print(f"OK: {count} cuadros en {RES.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
