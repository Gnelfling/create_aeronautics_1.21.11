"""Build and stage a local three-JAR test profile from authorized inputs."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys

from prepare import ROOT


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--assets-from", required=True, type=Path,
                        help="Local Git object database containing the authorized, pinned resources")
    parser.add_argument("--source", type=Path, help="Use an existing Git clone for the pinned dependency sources")
    parser.add_argument("--verify", action="store_true", help="Run server GameTests and the disposable restart test")
    args = parser.parse_args()
    if not shutil.which("git"):
        parser.error("Install Git and add it to PATH")
    assets = args.assets_from.resolve()
    prepare = [sys.executable, "tools/prepare.py", "--assets-from", str(assets)]
    if args.source:
        prepare.extend(["--source", str(args.source.resolve())])
    subprocess.run(prepare, cwd=ROOT, check=True)
    wrapper = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    gradle = [str(wrapper), "--console=plain", "-PvanillaClientGameTest=true"]
    subprocess.run(gradle + ["build", "build4In1Jar", "testRapier"], cwd=ROOT, check=True)
    if args.verify:
        subprocess.run(gradle + [":aeronautics:runGameTest"], cwd=ROOT, check=True)
        subprocess.run(gradle + [":aeronautics:runProductionServerSmoke", ":aeronautics:runProductionVerify"],
                       cwd=ROOT, check=True)
    subprocess.run([sys.executable, "tools/distribution.py"], cwd=ROOT, check=True)


if __name__ == "__main__":
    main()
