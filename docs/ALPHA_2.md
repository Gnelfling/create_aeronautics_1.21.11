# Fabric 1.21.11 alpha 2

**Use the setup ZIP for a fresh install.** This is an unofficial port. Back up your whole server offline and use a disposable test world. The large-coordinate vehicle limitation from alpha 1 remains.

## Windows installation

1. Install Java 21 and Fabric Loader 0.18.3 for Minecraft Java 1.21.11. Make sure Java 21 is on PATH or JAVA_HOME. Both clients and servers use Fabric.
2. Download the file ending in **setup.zip** from [the prerelease](https://github.com/Gnelfling/create_aeronautics_1.21.11/releases/tag/v1.0.0-alpha.2-mc1.21.11). Extract the entire ZIP into a new folder.
3. Run **Install-Windows.cmd**. Confirm only if you have permission to use the pinned upstream resources. The script downloads the dependencies and builds the local resource JAR. The terminal equivalent on Windows or Linux is `java -jar Install.jar --authorized-assets`.
4. Use the **five files** in `installed/mods` in each new test instance. Keep Install.jar outside Minecraft. Retire older Aeronautics files first and avoid duplicate copies of any bundled libraries. The installer never modifies your game directory.
5. On subsequent compatible updates, replace the old four-in-one JAR with the new one. Rerun the setup in a fresh folder if the pinned dependencies or resources change. No local build is needed.

| Component | Pin |
|---|---|
| Java / Minecraft / Fabric Loader | 21 / 1.21.11 / 0.18.3 |
| Fabric API | 0.141.6+1.21.11 |
| Create Fly | 1.21.11-6.0.9-5 including Ponder and Flywheel |
| Forge Config API Port **Fabric edition** | 21.11.1 |
| Four-in-one | Aeronautics, Simulated and Offroad 1.0.0-alpha.2+mc1.21.11, Sable 2.0.3-fabric.1.21.11-port |
| Other bundled libraries | Sable Companion common 1.6.0, MixinExtras 0.5.5, Energy 4.2.0, LZ4 Java 1.11.0, Maven Artifact 3.8.5 |
| Local resources | LyXith/create-aeronautics-fly at 69001da85abeeac0578fac78e55705f1ca7970e6 |

## Bootstrap fix and verification

The original initializers invoked a version-specific static NonNullSupplier.lazy method. The pinned implementation has it, but another class with that fully qualified name can be loaded first. An external mod causing the original failure has not been identified. The three initializers now use lazy JVM class initialization. Simulated compiles its Registrate fork and all callers against a private package, including the transformed Porting Lib classes. The release check rejects any legacy Registrate reference in class files. The production probe mod provides a deliberately incompatible original class with no lazy method. The probe stays outside the release.

The [workflow](../.github/workflows/fabric.yml) runs on pushes, pull requests and manual dispatch. Linux publishes the **Fabric-1.21.11-four-in-one** workflow artifact after the checks. Windows runs compilation, packaging, JNI and server GameTests. The Actions artifact contains the four-in-one JAR and the setup ZIP. The setup ZIP already includes that same JAR.

For maintainers using JDK 21, Python 3.10+ and Git, run these commands from the root after accepting the Minecraft EULA for server tests.

```sh
python3 tools/prepare.py
./gradlew -PvanillaClientGameTest=true clean build build4In1Jar releaseSources testRapier
python3 tools/release.py
python3 tools/test_release.py -v
java -jar build/release/Install.jar --authorized-assets
./gradlew -PvanillaClientGameTest=true -PreleaseProfile :aeronautics:runProductionServerSmoke :aeronautics:runProductionClientSmoke :aeronautics:runProductionVerify
AERO_RELEASE=1 xvfb-run -a python3 tools/multiplayer.py
```

For headless server CI use `--server-only` instead of `--authorized-assets` and omit client tasks. Only publish the filtered files in build/release. The Gradle output in build/libs can contain reserved files. Keep installed/mods and any personal build private. The JAR includes the [third-party terms](../notices/README.md), library sources and Sable's PolyForm Shield terms. The local presentation resources remain reserved.

## Local test record

The clean build on Java 21 Linux x86-64 passed 83 server GameTests at the default origin, four buoyancy unit tests, two native drop scenarios, five split-layout tests and four prerelease packaging tests. The Java installer verified 1,540 local resource files and staged the five-file profile. The installed release JAR and the JAR in the setup ZIP have the same SHA-256.

The production Fabric client and dedicated server started. With a test-only original-package NonNullSupplier lacking lazy, the server saved a moving body carrying 17 copper ingots, reloaded its UUID, disassembled it and verified the restored inventory and absence of the retired body on a third boot. See [selected console output](validation/alpha-2.txt). Offline authentication and Realms requests failed in the isolated environment. Windows command execution and the original user's full mod list have not been tested here.
