"""Launch a loopback-only dedicated server and two graphical test clients on Linux."""
from contextlib import ExitStack
import json
import os
from pathlib import Path
import socket
import subprocess
import time
import uuid
import zipfile

from prepare import ROOT

BASE = ROOT / "aeronautics/build/multiplayer"


def main():
    is_windows = os.name == "nt"
    if not is_windows and not os.environ.get("DISPLAY"):
        raise RuntimeError("Use a Linux desktop or xvfb-run -a")
    gradlew = str(ROOT / ("gradlew.bat" if is_windows else "gradlew"))
    gradle_args = [gradlew, "--console=plain", "-PvanillaClientGameTest=true"]
    if os.environ.get("AERO_RELEASE"):
        gradle_args.append("-PreleaseProfile")
    if os.environ.get("AERO_EXTRA_MODS"):
        gradle_args.append("-PextraProductionMods=" + os.environ["AERO_EXTRA_MODS"])
    if os.environ.get("AERO_EXTRAS_FIRST"):
        gradle_args.append("-PextrasFirst=true")
    gradle_args.append(":aeronautics:prepareMultiplayerTest")
    subprocess.run(gradle_args, cwd=ROOT, check=True)
    launch = json.loads((BASE / "launch.json").read_text())
    if launch["minecraft"] != "1.21.11":
        raise ValueError("Wrong game version")
    session = str(uuid.uuid4())
    test = BASE / session
    test.mkdir()
    print("Two-player test logs", test, flush=True)
    server = BASE / "server"
    server.mkdir(exist_ok=True)
    with socket.socket() as port:
        port.bind(("127.0.0.1", 0))
        number = port.getsockname()[1]
    flat = {"biome": "minecraft:plains", "layers": [
        {"height": 1, "block": "minecraft:bedrock"}, {"height": 3, "block": "minecraft:dirt"}]}
    (server / "eula.txt").write_text("eula=true\n")
    (server / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={number}\nlevel-name=test-{session}\nonline-mode=false\n"
        f"level-type=minecraft:flat\ngenerator-settings={json.dumps(flat)}\n"
        "spawn-protection=0\ngamemode=creative\nmax-players=2\nview-distance=3\nsimulation-distance=3\n"
        "generate-structures=false\nenforce-secure-profile=false\ndifficulty=peaceful\n")
    props = test / "installer.jar"
    with zipfile.ZipFile(props, "w") as jar:
        jar.writestr("install.properties", f"fabric-loader-version={launch['loader']}\ngame-version={launch['minecraft']}\n")
    base = [launch["java"], "-XX:ActiveProcessorCount=2", "-XX:+UseSerialGC",
            "-Dfabric.addMods=" + launch["mods"], "-Daeronautics.multiplayer=" + str(test)]
    processes = {}
    deadline = time.monotonic() + 360
    with ExitStack() as stack:
        def start(key, directory, args):
            log = stack.enter_context((test / (key + ".log")).open("wb"))
            processes[key] = subprocess.Popen(base + args, cwd=directory, stdout=log, stderr=subprocess.STDOUT)

        def check():
            if time.monotonic() > deadline:
                raise TimeoutError("Two-player test timed out")
            for key, process in processes.items():
                if process.poll() not in (None, 0):
                    raise RuntimeError(f"{key} exited with {process.returncode}")
            time.sleep(.5)

        try:
            start("server", server, ["-Xmx1G", "-Daeronautics.disposable=" + session,
                  "-cp", launch["server"] + os.pathsep + str(props), launch["serverMain"], "nogui"])
            while not (test / "listening").exists():
                check()
                if processes["server"].poll() is not None:
                    raise RuntimeError("Server stopped before accepting clients")
            for name in ("A", "B"):
                client = test / name
                client.mkdir()
                (client / "options.txt").write_text("renderDistance:3\nsimulationDistance:5\nmaxFps:20\n"
                        "enableVsync:false\nshowAutosaveIndicator:false\nonboardAccessibility:false\n"
                        "skipMultiplayerWarning:true\npauseOnLostFocus:false\n")
                start(name, client, ["-Xmx1350M", "-Daeronautics.observer=" + name, "-cp", launch["client"],
                      launch["clientMain"], "--assetsDir", launch["assets"], "--assetIndex", launch["index"],
                      "--gameDir", str(client), "--width", "640", "--height", "400", "--username", "Observer" + name,
                      "--version", launch["minecraft"], "--accessToken", "0",
                      "--quickPlayMultiplayer", "127.0.0.1:" + str(number)])
            while any(p.poll() is None for p in processes.values()):
                check()
            check()
        finally:
            for process in processes.values():
                if process.poll() is None:
                    process.terminate()
                    try:
                        process.wait(timeout=10)
                    except subprocess.TimeoutExpired:
                        process.kill()
                        process.wait()
    if (test / "A-ready").read_text() == (test / "B-ready").read_text():
        raise RuntimeError("Expected two distinct player identities")
    body = (test / "landed").read_text().split()[0]
    for key in processes:
        lines = (test / (key + ".log")).read_text(errors="replace").splitlines()
        marker = "AERONAUTICS_" + ("TWO_PLAYERS" if key == "server" else "OBSERVER_" + key) + "_OK " + body
        if not any(marker in line for line in lines) or any("/FATAL]" in line for line in lines):
            raise RuntimeError(f"Missing success marker or fatal error in {key}.log")
        for line in lines:
            if marker in line or " matched " + body in line:
                print(line)


if __name__ == "__main__":
    main()
