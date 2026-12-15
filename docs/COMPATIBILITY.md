> This is the alpha 1 baseline. For the current release see [alpha 2 installation and validation](ALPHA_2.md).

# Minecraft Java Edition 1.21.11 compatibility

## Which source tree is this?

* [Official Simulated Project](https://github.com/Creators-of-Aeronautics/Simulated-Project/tree/1080f2a98658bd4444586c5b8fd2d7776eadb4ab) at `1080f2a98658bd4444586c5b8fd2d7776eadb4ab` reports 1.3.3 for Minecraft 1.21.1. Its common and NeoForge projects produce three runtime modules. The official bundled project uses NeoForge JarJar for Simulated, Aeronautics and Offroad, with external Sable. It uses NeoForge 21.1.247, Parchment 2024.11.10, Create 6.0.10-280, Ponder 1.0.81 and Flywheel 1.0.6.
* [LyXith's Fabric repository](https://github.com/LyXith/create-aeronautics-fly) advertised one branch, `fabric-1.21.11`, and no tags. Reading gradle.properties at all 45 reachable commits yielded ten for 1.21.10, **one for 1.21.11**, and 34 for 26.3. The observed tip `943753a38209dde0f24eaeacc89240772d9e5581` requires Java 25. Its later client and rendering fixes target different mappings.
* This port starts at [69001da85abeeac0578fac78e55705f1ca7970e6](https://github.com/LyXith/create-aeronautics-fly/tree/69001da85abeeac0578fac78e55705f1ca7970e6) by bobqianic, with the 1.3.0 gameplay baseline. Parent `790455c1aa616a8f9d65eb6d6335341639f3311f` still uses 1.21.10. Child `926ce615b5a860bc575faa4294c2151b80a2ff1d` moves to 26.3. This retains the earlier collision, placement, wireless, sail, Levitite and CI work. No blanket claim of parity with 1.3.3.
* [Sable main](https://github.com/ryanhcode/sable/tree/a327fe9168876b73caae72b5854e7f9a5bc2d69b) reports 2.0.7 for 1.21.1. The Modrinth Sable catalog inspected had no 1.21.11 release. [LyXith/sable-port](https://github.com/LyXith/sable-port/tree/113035f369cf737b4c8a8c2262c609939d5dab22) targets 26.3. The selected historical Fabric tree already contains the matched 1.21.11 Sable sources, tree `34e283e488b65b58470572ed4df2c00353dd1098`.
* [Create Fly on Modrinth](https://modrinth.com/mod/create-fly/version/fn0H9rSj) and the actual JAR both identify [ZurrTum/Create-Fly](https://github.com/ZurrTum/Create-Fly/tree/ba4a8785069a3b1cc182cfaf881178a72150cbae). Tag `v6.0.9-1.21.11-5` resolves to `ba4a8785069a3b1cc182cfaf881178a72150cbae`. The [CurseForge listing](https://www.curseforge.com/minecraft/mc-mods/create-fly/files/7658527) names the same build. The tested binary came from Modrinth.

## Dependency matrix

| Component | Pin | Scope and evidence |
|---|---|---|
| Minecraft Java | 1.21.11 | Exact Fabric metadata. Client and server SHA-1 matched Mojang's manifest. |
| JDK | Temurin 21.0.13.1+2-LTS | Linux x86-64. Target bytecode 21. |
| Gradle / Fabric Loom | 9.5.1 / 1.17.20 | Verified wrapper and distribution. Official Mojang names at compile time and Fabric intermediary after remapping. |
| Fabric Loader / Fabric API | 0.18.3 / [0.141.6+1.21.11](https://modrinth.com/mod/fabric-api/version/6qAuTtLR) | Server and client. Fabric API SHA-256 `bdff7fd7e220085cfad2ff9b1f40dde6534ae0b96cf378f97a374bc54cb9ed0f`. |
| Create Fly | 1.21.11-6.0.9-5 | Mod ID create, version 6.0.9-5. SHA-256 `55f59380921fada030cd1adaba950393d492f731c2e4d982294d34258c739b9b`. |
| Flywheel / Ponder / Catnip | Create Fly build 5 | Provided by Create Fly under com.zurrtum.create. No additional standalone rendering mods required for the tested profile. |
| Simulated / Aeronautics / Offroad | 1.0.0-alpha.1+mc1.21.11 | Fabric entrypoints on both sides, original IDs. Aeronautics nests the other gameplay modules. |
| Sable | 2.0.3-fabric.1.21.11-port | Local input, compiled together. Uses actual moving levels, plot storage, collisions, networking and Rapier. |
| Sable Companion | dev.ryanhcode.sable-companion:sable-companion-common-1.21.1:1.6.0 | Historical common math and interfaces used by the Fabric bridge. Packed locally with the active service provider. Do not install a 1.21.1 mod file. |
| Rapier JNI | Sable archive SHA-256 `427caa80b6b7d365703c3196b20aa29097ebf7fe5a61e20ed8c57b2a71ba0401` | Contains x86-64 and aarch64 for Linux, Windows and macOS. Only Linux x86-64 executed here. Native version determined by content hash. |
| Mixin / MixinExtras | 0.8.7 / 0.5.5 | Loader plus locally included MixinExtras. Some annotation processor warnings on third-party classes. Actual remapped launches exercised loaded targets only. |
| Forge Config API Port / Energy | 21.11.1 / 4.2.0 | Nested locally in Sable and Simulated respectively. |
| LZ4 / Maven Artifact | at.yawk.lz4 1.11.0 / 3.8.5 | Local nested libraries. |
| Porting Lib / Veil | 3.1.0-beta.39+1.21.1 / 4.0.1 | Historical compile inputs. Selected Porting Lib classes are adapted at build time. Local shims supply the Veil surface. No standalone 1.21.1 runtime dependencies. |
| Optional APIs | CC:Tweaked 1.117.1, JEI 27.44.0.104, Nature's Compass 2.5.0, Explorer's Compass 2.5.1, Sodium 0.8.14, ScalableLux 0.1.6+fabric.c25518a | Compile-time inputs. Optional integration gameplay remains unverified. |
| Optional rendering tests | Iris 1.10.8, EntityCulling 1.11.2, Sodium 0.8.14 | Kept separate from the validated vanilla rendering profile. |

The direct Modrinth Maven endpoint returned HTTP 500 for Create Fly and Sodium. The exact CDN URLs and SHA-512 hashes for all ten downloaded files are in [the lock file](../gradle/modrinth.lock.json). Additional repositories are declared in the Gradle files. The original historical wrapper JAR differed from the Gradle release checksum. This checkout uses the official wrapper with SHA-256 `497c8c2a7e5031f6aa847f88104aa80a93532ec32ee17bdb8d1d2f67a194a9c7`.

## 1.21.11 API boundaries

The historical port supplies Fabric entrypoints, lifecycle events, registry shims, custom payload codecs and client receivers. The current Minecraft API uses Identifier, registry-aware ValueInput/ValueOutput, data components, render-state extraction and SubmitNodeCollector. Sable moves block entities by serializing them and reading TagValueInput at the destination. Copying a Create source position or network ID verbatim across that operation leaves the rotor connected to the original world. The Simulated move mixin clears the destination graph and schedules normal Create propagation. The save mixin retires explicitly removed bodies before Sable drains queued chunk unloads, using its normal observer and pointer-deletion path.

The shared slot codec uses ItemStack.CODEC and HolderLookup.Provider with NbtOps. Transfer checks compare components and respect simulation, slot bounds and stack limits. The assembly receiver checks player state, loaded chunks, Sable-aware reach and permissions at the projected position. Other payloads have not received a full abuse or desynchronization audit.

Inherited exclusions remain visible in gradle/fabric-module.gradle and the pinned sable/build.gradle. They include alternate renderer hooks, debug visuals, optional compatibility and UDP paths. The local tests use ordinary Fabric networking and vanilla rendering. Inspect [the final report](FINAL_REPORT.md) before evaluating the port on a world copy.

## Large world coordinates

The supplied Linux x86-64 Rapier library loses small movements at large coordinates. Run `./gradlew -PvanillaClientGameTest=true testRapier` to reproduce the native measurement. The launch harness creates a free box with constant acceleration of 10 blocks/s² along Z in a separate scene for each origin. It integrates nine 50 ms ticks with four steps each and reports the displacement. Only the short-range cases are assertions. Read the [measurements](validation/run-24.txt) for the long-range diagnostics.

| Starting Z | Measured travel in blocks |
|---|---|
| 0 and 1,024 | 1.01953125 |
| 30,000 | 1.01171875 |
| 100,000 | 1.0 |
| 300,000, 600,000 and 1,200,000 | 0.0 |

The native test involves no vehicles or Minecraft networking. The [world test](validation/run-23.txt) at 1,200,000 also shows effectively zero Z displacement for both wheel fixtures despite positive velocity. The pattern is consistent with precision loss in the native solver. These short samples do not establish a safe coordinate limit. Do not rely on far-coordinate vehicle travel. A fix needs consistent coordinates across rigid bodies, terrain contacts, constraints and saves. Applying extra wheel force would change normal gameplay.
