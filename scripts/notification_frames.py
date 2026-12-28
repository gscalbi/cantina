#!/usr/bin/env python3
"""Vuelve a generar los dibujos de la notificación de Android desde las escenas de la app (OrderScene.kt).

Pide un emulador con Android 11 o más nuevo en ANDROID_SERIAL. Instala la app debug y reemplaza en androidApp los
recursos `notification_*` generados. Los recortes y los tiempos están en NotificationFramesActivity.kt.
"""
import io
import os
import pathlib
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
    deadline = time.monotonic() + 300
    while b"done" not in adb("shell", f"run-as {PACKAGE} ls files/notification_frames 2>/dev/null || true"):
        if time.monotonic() > deadline:
            sys.exit("La app no terminó de exportar los cuadros.")
        time.sleep(1)
    archive = adb("exec-out", "run-as", PACKAGE, "tar", "-c", "-C", "files/notification_frames", ".")
    drawables = RES / "drawable-nodpi"
    for old in drawables.glob("notification_*.webp"):
        old.unlink()
    with tarfile.open(fileobj=io.BytesIO(archive)) as tar:
        for member in tar.getmembers():
            if member.name.endswith(".webp"):
                target = drawables / pathlib.PurePosixPath(member.name).name
                target.write_bytes(tar.extractfile(member).read())
                print(f"{target.name}: {target.stat().st_size // 1024} KB")


if __name__ == "__main__":
    main()
