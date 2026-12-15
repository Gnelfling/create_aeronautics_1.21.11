"""Split the local build into the MIT gameplay JAR and an unpublishable local companion."""
from io import BytesIO
import hashlib
import json
from pathlib import Path
import shutil
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED

from prepare import ROOT, LOCAL, LOCK, artifact

PREFIXES = {
    "aeronautics": "dev/eriksonn/aeronautics/",
    "simulated": "dev/simulated_team/simulated/",
    "offroad": "dev/ryanhcode/offroad/",
}
CHILDREN = ("simulated", "offroad")
VERSION = next(line.split("=", 1)[1] for line in (ROOT / "gradle.properties").read_text().splitlines()
               if line.startswith("mod_version="))
DIST = ROOT / "dist"
CODE = DIST / f"aeronautics-unofficial-{VERSION}.jar"
SUPPORT = LOCAL / f"aeronautics-local-{VERSION}.jar"
BUNDLE = ROOT / f"build/libs/create-aeronautics-4in1-fabric-1.21.11-{VERSION}.jar"


def check(ok, reason):
    if not ok:
        raise ValueError(reason)


def encode(data):
    return (json.dumps(data, sort_keys=True, indent=2) + "\n").encode()


def pack(files):
    out = BytesIO()
    with ZipFile(out, "w") as jar:
        for path, content in sorted(files.items()):
            jar.writestr(ZipInfo(path), content, compress_type=ZIP_DEFLATED, compresslevel=7)
    return out.getvalue()


def publishable(mod, path):
    if path in ("fabric.mod.json", "META-INF/MANIFEST.MF", "LICENSE.md", f"{mod}.accesswidener",
                f"{mod}.mixins.json", f"{mod}-fabric.mixins.json", f"{mod}.refmap.json"):
        return True
    if path.startswith(PREFIXES[mod]) and path.endswith(".class"):
        return "/gametest/" not in path and "/probe/" not in path
    if path.startswith("META-INF/services/dev."):
        return True
    if path.startswith("data/") and path.endswith((".json", ".nbt")):
        return any((ROOT / mod / "src" / source / "resources" / path).is_file()
                   for source in ("main", "generated"))
    return False


def audit(jar, mod="aeronautics"):
    with ZipFile(BytesIO(jar)) as archive:
        check(archive.testzip() is None, f"Invalid CRC in {mod}")
        paths = set(archive.namelist())
        check(len(paths) == len(archive.namelist()), f"Duplicate entry in {mod}")
        meta = json.loads(archive.read("fabric.mod.json"))
        check(meta["id"] == mod and meta["version"] == VERSION, mod)
        check(meta["depends"]["minecraft"] == "1.21.11", mod)
        check(archive.read("LICENSE.md") == (ROOT / "LICENSE.md").read_bytes(), "Missing notice")
        for side in ("client", "main"):
            for entry in meta["entrypoints"][side]:
                check(entry.replace(".", "/") + ".class" in paths, entry)
        for config in meta["mixins"]:
            mixins = json.loads(archive.read(config))
            for side in ("mixins", "client", "server"):
                for name in mixins.get(side, []):
                    target = (mixins["package"] + "." + name).replace(".", "/") + ".class"
                    check(target in paths, target)
        for path in paths:
            if mod == "aeronautics" and path in {f"META-INF/jars/{m}.jar" for m in CHILDREN}:
                audit(archive.read(path), Path(path).stem)
            else:
                check(publishable(mod, path), "Unapproved entry " + path)
        if mod == "aeronautics":
            check({p["file"] for p in meta["jars"]} == {f"META-INF/jars/{m}.jar" for m in CHILDREN}, "Bundle")
            check(meta["depends"]["aeronautics_local"] == VERSION, "Local input must be required")
            check(all(f"META-INF/jars/{m}.jar" in paths for m in CHILDREN), "Missing module")
        print("Checked", mod, sum(p.endswith(".class") for p in paths), "classes")


def split(archive, mod):
    shared, private = {}, {}
    meta = json.loads(archive.read("fabric.mod.json"))
    local = {"schemaVersion": 1, "id": mod + "_local", "version": VERSION,
             "name": f"Local inputs for {mod} (do not distribute)", "environment": "*", "jars": []}
    children = {f"META-INF/jars/{m}.jar": m for m in CHILDREN} if mod == "aeronautics" else {}
    for path in archive.namelist():
        if path.endswith("/") or path.startswith(".cache/") or path == "fabric.mod.json":
            continue
        data = archive.read(path)
        if path in children:
            private_name = path.replace(".jar", "_local.jar")
            with ZipFile(BytesIO(data)) as nested:
                shared[path], private[private_name] = split(nested, children[path])
            local["jars"].append({"file": private_name})
        elif publishable(mod, path):
            shared[path] = data
        else:
            private[path] = data
            if path.endswith(".jar"):
                local["jars"].append({"file": path})
    meta["depends"][mod + "_local"] = VERSION
    meta["jars"] = [{"file": path} for path in children]
    shared["fabric.mod.json"] = encode(meta)
    private["fabric.mod.json"] = encode(local)
    private["LICENSE.md"] = shared["LICENSE.md"]
    return pack(shared), pack(private)


def main():
    with ZipFile(BUNDLE) as bundle:
        code, support = split(bundle, "aeronautics")
    audit(code)
    DIST.mkdir(exist_ok=True)
    CODE.write_bytes(code)
    SUPPORT.write_bytes(support)
    print("Shareable gameplay JAR", CODE, hashlib.sha256(code).hexdigest())
    print("Local only, never upload", SUPPORT)
    # Stage the original, single combined build separately for a simple private installation.
    if all((ROOT / mod / "src/main/resources/assets" / mod).is_dir() for mod in PREFIXES):
        dest = LOCAL / "installation" / VERSION / "mods"
        dest.mkdir(parents=True, exist_ok=True)
        for name in ("create-fly", "fabric-api"):
            path = artifact(name)
            check(hashlib.sha512(path.read_bytes()).hexdigest() == LOCK[name]["sha512"], name)
            shutil.copyfile(path, dest / path.name)
        shutil.copyfile(BUNDLE, dest / BUNDLE.name)
        print("Personal test installation staged at", dest)
    else:
        print("No installation staged. Supply authorized local assets first.")


if __name__ == "__main__":
    main()
