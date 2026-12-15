"""Create the four-module release and a standalone local installer, without asset payloads."""
import hashlib
import subprocess
from distribution import BUNDLE, ROOT, VERSION, BytesIO, ZipFile, check, encode, json, pack
from prepare import LOCK

OUT = ROOT / "build/release"
MODS = ("aeronautics", "simulated", "offroad", "sable")
JAR = OUT / BUNDLE.name
FC = "forgeconfigapiport-fabric-21.11.1.jar"
FC_URL = "https://raw.githubusercontent.com/Fuzss/modresources/main/maven/fuzs/forgeconfigapiport/forgeconfigapiport-fabric/21.11.1/" + FC
FC_SHA = "85004a56cc8b06d412a58605ef5c04bf4c99882458ecbfd894c4bbb922d75fea"


def sources():
    result = {"simulated/build.gradle": (ROOT/"simulated/build.gradle").read_bytes()}
    for source in ("build/generated/privateRegistrate", "src/main/java/io", "src/main/java/foundry"):
        base = ROOT / "simulated" / source
        paths = list(base.rglob("*.java"))
        check(paths, source)
        for path in paths:
            result[path.relative_to(ROOT).as_posix()] = path.read_bytes()
    for module in ("models", "data", "conditions"):
        path = ROOT / f"build/porting-sources/{module}-3.1.0-beta.39+1.21.1-sources.jar"
        with ZipFile(path) as jar:
            names = [n for n in jar.namelist() if n.endswith(".java") and ".." not in n]
            check(names, module)
            for n in names:
                result[f"porting-lib/{module}/{n}"] = jar.read(n)
    return pack(result)


def strip(data, mod):
    with ZipFile(BytesIO(data)) as z:
        files = {n:z.read(n) for n in z.namelist() if not n.endswith("/") and
                 not n.startswith(("assets/", "datagen/", ".cache/")) and not n.endswith(".png")}
    metadata = json.loads(files["fabric.mod.json"])
    check(metadata["id"] == mod and metadata["depends"]["minecraft"] == "1.21.11", mod)
    metadata.pop("icon", None)
    if mod == "simulated":
        key = "META-INF/jars/energy-4.2.0.jar"
        with ZipFile(BytesIO(files[key])) as energy:
            api = {n:energy.read(n) for n in energy.namelist() if not n.startswith("assets/") and not n.endswith("/")}
        info = json.loads(api["fabric.mod.json"])
        info.pop("icon", None)
        api["fabric.mod.json"] = encode(info)
        files[key] = pack(api)
    if mod == "sable":
        key = "META-INF/jars/" + FC
        check(hashlib.sha256(files.pop(key)).hexdigest() == FC_SHA, FC)
        metadata["jars"].remove({"file":key})
        metadata["depends"]["forgeconfigapiport"] = "21.11.1"
        check("LICENSE-sable.md" in files, "Sable license")
    else:
        check("LICENSE.md" in files, mod)
    if mod == "aeronautics":
        for m in MODS[1:]:
            key = f"META-INF/jars/{m}.jar"
            files[key] = strip(files[key], m)
        for p in (ROOT/"notices").iterdir():
            files["META-INF/notices/"+p.name] = p.read_bytes()
        files["META-INF/compat-sources.zip"] = sources()
    files["fabric.mod.json"] = encode(metadata)
    return pack(files)


def validate(data):
    seen = set()
    def visit(blob):
        with ZipFile(BytesIO(blob)) as z:
            check(z.testzip() is None, "CRC")
            meta = json.loads(z.read("fabric.mod.json"))
            mod = meta["id"]
            check(mod not in seen, mod)
            seen.add(mod)
            if mod in MODS:
                check(meta["depends"]["minecraft"] == "1.21.11", mod)
                refmap = mod + ".refmap.json"
                if refmap in z.namelist():
                    check(b"{,1}:" not in z.read(refmap), refmap)
                for side in ("main","client"):
                    for name in meta["entrypoints"][side]:
                        check(name.replace(".","/")+".class" in z.namelist(), name)
            if mod == "simulated":
                check("dev/aeronautics_port/internal/registrate/util/nullness/NonNullSupplier.class" in z.namelist(), mod)
                check("dev/aeronautics_port/internal/create/foundation/data/CreateRegistrate.class" in z.namelist(), mod)
            for n in z.namelist():
                check(not n.startswith("assets/") and not n.endswith((".ogg",".png")) and
                      "/gametest/" not in n and "/probe/" not in n, n)
                if mod in MODS and n.endswith(".class"):
                    check(not n.startswith("com/zurrtum/create/"), n)
                if n.endswith(".class"):
                    c = z.read(n)
                    check(b"com/tterrag/registrate" not in c and b"com.tterrag.registrate" not in c, n)
                    check(b"com/zurrtum/create/foundation/data/CreateRegistrate" not in c
                          and b"com.zurrtum.create.foundation.data.CreateRegistrate" not in c, n)
                if n.endswith(".jar"):
                    check({"file":n} in meta.get("jars",[]), n)
                    visit(z.read(n))
    visit(data)
    check(set(MODS) <= seen and "forgeconfigapiport" not in seen, str(seen))
    print("Verified release modules and libraries", sorted(seen))


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    data = strip(BUNDLE.read_bytes(), "aeronautics")
    validate(data)
    JAR.write_bytes(data)
    print(JAR.name, hashlib.sha256(data).hexdigest())
    config = {"bundle":JAR.name, "bundleHash":hashlib.sha256(data).hexdigest(),
              "forge":FC_URL, "forgeHash":FC_SHA}
    for name in ("fabric-api","create-fly"):
        config[name] = LOCK[name]["url"]
        config[name+"Hash"] = LOCK[name]["sha512"]
    classes = ROOT/"build/installer-classes"
    subprocess.run(["javac","--release","21","-d",str(classes),"tools/installer/Install.java"],check=True)
    files = {"META-INF/MANIFEST.MF":b"Manifest-Version: 1.0\r\nMain-Class: Install\r\n\r\n",
             "downloads.properties":"".join(f"{k}={v}\n" for k,v in config.items()).encode()}
    files.update({p.name:p.read_bytes() for p in classes.glob("Install*.class")})
    installer = pack(files)
    (OUT/"Install.jar").write_bytes(installer)
    kit = {JAR.name:data,"Install.jar":installer,"LICENSE.md":(ROOT/"LICENSE.md").read_bytes()}
    for file in ("Install-Windows.cmd","INSTALL.txt"):
        kit[file] = (ROOT/"tools/installer"/file).read_text(encoding="utf-8").replace("\n","\r\n").encode()
    (OUT/f"Aeronautics-Fabric-{VERSION}-setup.zip").write_bytes(pack(kit))


if __name__ == "__main__":
    main()
