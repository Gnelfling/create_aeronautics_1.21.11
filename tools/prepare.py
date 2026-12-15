"""Prepare pinned local inputs without including them in the project history."""
import argparse
import hashlib
import io
import json
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import subprocess
import time
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
LOCAL = ROOT / "local"
UPSTREAM = "https://github.com/LyXith/create-aeronautics-fly.git"
BASE = "69001da85abeeac0578fac78e55705f1ca7970e6"
MODS = ("simulated", "offroad", "aeronautics")
INPUTS = ["sable"] + ["simulated/src/main/java/" + p for p in ("com", "foundry", "io")]
ASSETS = [f"{mod}/src/{source}/resources/assets" for mod in MODS for source in ("main", "generated")]
LOCK = json.loads((ROOT / "gradle/modrinth.lock.json").read_text())


def artifact(name):
    info = LOCK[name]
    version = info["version"]
    return LOCAL / "maven/maven/modrinth" / name / version / f"{name}-{version}.jar"


def fetch(name):
    info = LOCK[name]
    path = artifact(name)
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.exists() and hashlib.sha512(path.read_bytes()).hexdigest() == info["sha512"]:
        return
    if not info["url"].startswith("https://cdn.modrinth.com/"):
        raise ValueError(name)
    for attempt in range(3):
        try:
            request = urllib.request.Request(info["url"], headers={"User-Agent": "Unofficial-Aeronautics-1.21.11/1.0"})
            with urllib.request.urlopen(request, timeout=100) as response:
                data = response.read()
            break
        except OSError:
            if attempt == 2:
                raise
            time.sleep(2 ** attempt)
    if hashlib.sha512(data).hexdigest() != info["sha512"]:
        raise ValueError("SHA-512 mismatch for " + name)
    path.write_bytes(data)
    print("Verified", name, info["version"])


def materialize(source, paths):
    """Read only committed blobs. Never replace modified or untracked sources."""
    archive = subprocess.check_output(["git", "-C", str(source), "archive", "--format=zip", BASE, "--", *paths])
    with zipfile.ZipFile(io.BytesIO(archive)) as tree:
        for entry in tree.infolist():
            if entry.is_dir():
                continue
            path = ROOT / entry.filename
            if not path.resolve().is_relative_to(ROOT) or not any(entry.filename.startswith(d + "/") for d in paths):
                raise ValueError(entry.filename)
            content = tree.read(entry)
            if path.exists():
                if path.read_bytes() != content:
                    raise ValueError(f"Refusing to overwrite local edits to {path}")
                continue
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(content)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, help="Existing local Git checkout containing the pinned revision")
    parser.add_argument("--assets-from", type=Path, help="Git checkout containing the pinned presentation assets you may use locally")
    args = parser.parse_args()
    LOCAL.mkdir(exist_ok=True)
    source = args.source or LOCAL / "upstream"
    if not args.source and not source.exists():
        subprocess.run(["git", "init", "--bare", str(source)], check=True)
    if not args.source and subprocess.call(["git", "-C", str(source), "cat-file", "-e", BASE], stderr=subprocess.DEVNULL):
        subprocess.run(["git", "-C", str(source), "fetch", "--depth=1", UPSTREAM,
                        BASE + ":refs/tags/pinned-1.21.11"], check=True)
    materialize(source, INPUTS)
    if args.assets_from:
        materialize(args.assets_from, ASSETS)
    with ThreadPoolExecutor(max_workers=5) as pool:
        list(pool.map(fetch, LOCK))
    print("Ready for Gradle. Presentation assets supplied:", bool(args.assets_from))


if __name__ == "__main__":
    main()
