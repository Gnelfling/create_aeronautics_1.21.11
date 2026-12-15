# Unofficial Create Aeronautics for Fabric 1.21.11

Experimental version **1.0.0-alpha.3+mc1.21.11**, based on a historical 1.3.0 Fabric port. Independent of the Simulated Team, Creators of Aeronautics, Create Fly and Sable. Read the [alpha 1 test report](docs/FINAL_REPORT.md) and [compatibility matrix](docs/COMPATIBILITY.md). Use a disposable world first.

## Install the prebuilt alpha

[Download the setup ZIP from the Fabric prerelease](https://github.com/Gnelfling/create_aeronautics_1.21.11/releases/tag/v1.0.0-alpha.3-mc1.21.11). Extract it, run **Install-Windows.cmd** with Java 21 and copy all five files from **installed/mods** to a fresh Fabric 0.20.1 test instance. The installer fetches authorized presentation files locally. [Installation, pinned dependencies and the alpha 3 compatibility fixes](docs/ALPHA_3.md).

## Protect the survival world

1. Stop the server normally. Make an offline copy of the entire server directory, including all dimensions, region and entity data, player data, datapacks, configs, mod files and launcher settings. Keep another untouched copy elsewhere.
2. Start a copy on a separate port with a whitelist. First confirm that it loads and saves using the original mod set. Do not let either test process share the live world path.
3. Install the exact same versions on the test server and clients. Start with a fresh world before trying the copied save. Test inventory counts, redstone, remote rider movement, breaking and reassembling vehicles, chunk borders, logout and two full restarts.
4. If there are exceptions, lost blocks, duplicate cargo or teleportation, stop and restore the complete snapshot. Removing a mod from a save containing its blocks can destroy data. The alpha is unsuitable for the only copy of a world.

## Optional developer build

Use a **JDK 21**, Git and Python 3.10 or later. Gradle 9.5.1 is supplied via its verified wrapper. The build needs the internet on first use. The source archive and Git exports exclude reserved assets, Sable, natives and third-party compatibility inputs.

The pinned upstream object database is prepared under local/upstream by tools/prepare.py. For presentation assets provide a Git checkout containing the exact revision 69001da85abeeac0578fac78e55705f1ca7970e6 which you have permission to use. The script reads committed files only. If you have rights to the assets in that pinned revision, the following commands use the local copy prepared by the script. You can substitute a separate authorized checkout for local/upstream.

On Linux run

```sh
python3 tools/build_local.py --assets-from local/upstream --verify
```

On Windows, from a short path such as C:\aero, run

```powershell
py -3 tools\build_local.py --assets-from local\upstream --verify
```

The optional verification step runs Minecraft on disposable worlds. Read and agree to the [Minecraft EULA](https://www.minecraft.net/eula) before running server tests. The test tasks create their own eula.txt. These tests use a loopback server. Keep authentication enabled for a real server.

For the source-only workflow without the three presentation asset trees, run the following. Windows uses py -3 and .\gradlew.bat in place of python3 and ./gradlew.

```sh
python3 tools/prepare.py
./gradlew -PvanillaClientGameTest=true clean build build4In1Jar testRapier
./gradlew -PvanillaClientGameTest=true :aeronautics:runGameTest
python3 tools/distribution.py
python3 tools/test_distribution.py -v
```

Use a fresh checkout for the asset-free workflow. The preparation script never deletes existing local assets. If the upstream stops serving the historical commit, use the --source option of tools/prepare.py with a local Git clone containing that commit. Keep that checkout for rebuilds.

## Developer installation using the local build

Install [Fabric Loader 0.20.1](https://fabricmc.net/use/) for **Minecraft Java 1.21.11** on both sides. Set the profile and server to Java 21. Copy the three JARs from `local/installation/1.0.0-alpha.3+mc1.21.11/mods/` into each test instance's mods directory. The builder only stages the directory when the presentation assets are present.

| File | Purpose |
|---|---|
| fabric-api-0.141.7+1.21.11.jar | Fabric APIs |
| create-fly-1.21.11-6.0.9-5.jar | Create with its Ponder and Flywheel implementations |
| create-aeronautics-4in1-fabric-1.21.11-1.0.0-alpha.3+mc1.21.11.jar | Locally assembled Simulated, Aeronautics, Offroad and Sable, with nested libraries |

Keep exactly one copy of each module. Do not mix the bundle with separate Create, Sable, Simulated, Aeronautics, Offroad, Forge Config API Port, Energy, standalone Ponder or Flywheel files during baseline testing. The .sable/natives directory must be writable and allow native library loading.

**Optional split developer layout.** For the split layout replace the locally assembled four-in-one file with both `dist/aeronautics-unofficial-1.0.0-alpha.3+mc1.21.11.jar` and `local/aeronautics-local-1.0.0-alpha.3+mc1.21.11.jar`. Keep Fabric API and Create Fly. The gameplay JAR requires the local mod ID explicitly. Keep the generated companion and unfiltered four-in-one build local. The separately filtered prerelease is generated by tools/release.py.

## Verification commands

Run these separately after preparing inputs. Use a normal desktop for client testing or prefix the client commands with `xvfb-run -a` on Linux with Xvfb and Mesa. A GPU supporting the necessary OpenGL features is recommended. Client GameTests need the local assets.

```sh
./gradlew -PvanillaClientGameTest=true :aeronautics:runProductionServerSmoke :aeronautics:runProductionVerify
./gradlew -PvanillaClientGameTest=true :aeronautics:runProductionClientSmoke
./gradlew -PvanillaClientGameTest=true :aeronautics:runClientGameTest
./gradlew -PvanillaClientGameTest=true -PsplitBundle :aeronautics:runProductionServerSmoke :aeronautics:runProductionClientSmoke
```

The first command starts one smoke server and three successive test processes for save, reload/disassembly, and verification. Each sequence uses a new random world name. Client tests create their own worlds. Capture logs under aeronautics/build before running clean. For the server suite choose another grid origin with `-PtestOrigin=4096`. The default is 1024 on both horizontal axes. Rendering tests with the optional mods use the runClientGameTest task without -PvanillaClientGameTest=true.

### Two-client production test on Linux

After staging authorized inputs, use a Linux desktop or install Xvfb, xauth and Mesa. The following runs the production mod set on a new loopback-only server and two separate graphical clients. Run one copy at a time. It needs enough memory for three Java processes and Gradle.

```sh
LIBGL_ALWAYS_SOFTWARE=1 LP_NUM_THREADS=1 ALSOFT_DRIVERS=null xvfb-run -a -s "-screen 0 1280x800x24" python3 tools/multiplayer.py
```

Both test players must receive the same moving structure with its barrel and redstone, observe at least three blocks of motion and agree with the server's landing position within 0.25 blocks. Both must see disassembly, the restored blocks and zero remaining bodies. The test uses normal Sable network packets for the observations. Files in aeronautics/build/multiplayer coordinate the start and verification phases and retain the logs. The test add-on stays outside the gameplay build.

## Licensing and attribution

Copyright (c) The Simulated Team / The Creators of Aeronautics. The MIT code grant and asset exclusions are reproduced in [LICENSE.md](LICENSE.md). The Fabric migration is based on work by bobqianic published at [LyXith/create-aeronautics-fly](https://github.com/LyXith/create-aeronautics-fly/tree/69001da85abeeac0578fac78e55705f1ca7970e6). This checkout adds unofficial changes. All three asset trees are reserved, including models, textures, sounds and Ponder fixtures. Being able to fetch a file does not grant permission to redistribute it.

Sable by RyanHCode is a separate dependency under [PolyForm Shield 1.0.0](https://polyformproject.org/licenses/shield/1.0.0/) with a noncompetition condition. The pinned input includes its license and the Apache 2.0 Rapier notice. Sable Companion, Porting Lib, Registrate, Veil compatibility code and other local inputs retain their own applicable terms. Review those licenses before any use beyond personal testing. The developer split gameplay file and Git history exclude upstream mod binaries, game files and native libraries. The filtered prerelease includes the separately licensed Sable engine and natives. See [third-party terms](notices/README.md). The Gradle wrapper is build tooling under [Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0).
