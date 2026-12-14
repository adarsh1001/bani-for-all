"""Build the static PWA with the Android app's bundled Gurbani and resources."""

import hashlib
import shutil
from pathlib import Path

from tools.export_gurbani import export

WEB = Path(__file__).resolve().parent
REPO = WEB.parent
ANDROID = REPO / "app" / "src" / "main"
DIST = WEB / "dist"


def build():
    shutil.copytree(WEB / "src", DIST, dirs_exist_ok=True)
    assets = DIST / "assets"
    shutil.copyfile(REPO / "docs" / "icon.svg", assets / "icon.svg")
    shutil.copyfile(ANDROID / "res" / "font" / "noto_sans_gurmukhi.ttf", assets / "gurmukhi.ttf")
    for name in ("bead_tick.wav", "bead_tick_high.wav"):
        shutil.copyfile(ANDROID / "res" / "raw" / name, assets / name)
    shutil.copyfile(REPO / "LICENSE", DIST / "LICENSE")
    licenses = DIST / "licenses"
    licenses.mkdir(exist_ok=True)
    for name in ("MIT-ShabadOS-database.txt", "MIT-ShabadOS-gurmukhi.txt", "OFL-NotoSansGurmukhi.txt"):
        shutil.copyfile(REPO / "licenses" / name, licenses / name)
    data = DIST / "data"
    export(ANDROID / "assets" / "db" / "gurbani.db", data)
    shutil.copyfile(REPO / "tools" / "build-db" / "shabados.lock.json", data / "shabados.lock.json")

    # Any change to the app or the Android database invalidates the offline build.
    version = hashlib.sha256()
    for path in sorted(DIST.rglob("*")):
        if path.is_file():
            version.update(path.relative_to(DIST).as_posix().encode())
            version.update(hashlib.sha256(path.read_bytes()).digest())
    worker = DIST / "sw.js"
    worker.write_text(
        worker.read_text(encoding="utf-8").replace("__BANI_BUILD_VERSION__", version.hexdigest()[:16]),
        encoding="utf-8",
    )


if __name__ == "__main__":
    build()
