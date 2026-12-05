"""Restore the native dependencies missing from a clean v0.2.12 checkout."""
import hashlib
import json
import re
import sys
from pathlib import Path
from zipfile import ZipFile

repo = Path(__file__).resolve().parents[1]
main = repo / "app/src/main"
drivers = json.loads((repo / "devtools/drivers/bundled.json").read_text())
core = re.search(r"^md5: ([a-f0-9]{32})$", (repo / "core-version.txt").read_text(), re.M)[1]
libraries = {
    "libjoey64_libretro_android.so": core,
    "libvosk.so": "9e6ec65afe9e87c6d9b36ab15fd40146",
    "liblibrashader_capi.so": None,
    "libc++_shared.so": None,
}
files = {
    f"lib/arm64-v8a/{name}": (main / "jniLibs/arm64-v8a" / name, digest)
    for name, digest in libraries.items()
}
for driver in drivers["drivers"]:
    entry = "assets/drivers/" + driver["file"]
    files[entry] = (main / entry, driver["md5"])

with ZipFile(sys.argv[1]) as apk:
    for name, (_, digest) in files.items():
        if digest and hashlib.md5(apk.read(name)).hexdigest() != digest:
            sys.exit(f"Upstream binary does not match the pinned hash: {name}")
    for name, (destination, _) in files.items():
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_bytes(apk.read(name))
