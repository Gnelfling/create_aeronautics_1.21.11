# Unofficial Aeronautics alpha for Minecraft Java 1.21.11

**Verdict — suitable for disposable testing. Keep the existing survival world offline and untouched.** The port builds and runs with the real Sable and Rapier stack. It has passed tests for moving structures, powered rotors, wheels, balloon gas, inventory, rendering and persistence. Those checks cover selected scenarios. Both wheel tests failed at 1.2 million blocks. A complete flight, long-running survival operation and Windows execution remain unverified.

## Release and source

| Item | Location or value |
|---|---|
| Version | 1.0.0-alpha.1+mc1.21.11 |
| GitHub | No URL. The authenticated GitHub integration returned “Resource not accessible by integration (createRepository)” for the requested new private repository Gnelfling/Aeronautics-1.21.11. Nothing was pushed. |
| Local Git | /workspace/Aeronautics-1.21.11 on branch fabric-1.21.11 |
| Implementation revision | `805d5f8fd51c6aadaeb5c37f214f955cd2739817`. The native diagnostic is at `f452d758c1c731adeb9eba486cfeb40994bdae45`. The final documentation commit is recorded in the exported REVISION file and Git bundle HEAD. |
| Delivery | /workspace/Aeronautics-1.21.11-delivery.zip contains the files listed below, license, reports, sanitized test evidence and SHA256SUMS |
| Portable Git history | dist/Aeronautics-1.21.11.bundle, dist/Aeronautics-1.21.11.patch |
| Source archive | dist/Aeronautics-1.21.11-source.zip |
| Shareable gameplay JAR | dist/aeronautics-unofficial-1.0.0-alpha.1+mc1.21.11.jar, requires the locally generated companion |
| Gameplay SHA-256 | 6c773a6e65932bf672ea1dd5253394896282a6d87d382577ca9053ca569a1753 |
| Local three-file installation | local/installation/1.0.0-alpha.1+mc1.21.11/mods/ in the build workspace only |

Restore a working tree with history using `git clone -b fabric-1.21.11 Aeronautics-1.21.11.bundle Aeronautics-1.21.11`. Alternatively, apply the patch to an empty initialized repository with `git am --whitespace=nowarn /path/to/Aeronautics-1.21.11.patch`. The ZIP contains the tracked files. The build fetches pinned dependencies separately.

## What runs

This is an independent continuation of the [historical Fabric port](https://github.com/LyXith/create-aeronautics-fly/tree/69001da85abeeac0578fac78e55705f1ca7970e6) by bobqianic. Its baseline is Aeronautics 1.3.0. The current branch tip at inspection targets Minecraft 26.3. The official 1.3.3 targets 1.21.1. The [compatibility matrix](COMPATIBILITY.md) gives exact upstream revisions, hashes, optional mods and inherited exclusions.

The tested profile uses Java 21, Minecraft **1.21.11**, Fabric Loader **0.18.3**, Fabric API **0.141.6+1.21.11**, Create Fly **1.21.11-6.0.9-5** with bundled Ponder and Flywheel, and Sable **2.0.3-fabric.1.21.11-port**. The local bundle includes Sable Companion common 1.6.0, Forge Config API Port 21.11.1, Energy 4.2.0, MixinExtras 0.5.5, LZ4 1.11.0 and Maven Artifact 3.8.5. The JDK was Temurin 21.0.13.1+2-LTS on Linux x86-64. Gradle 9.5.1 and Fabric Loom 1.17.20 use official Mojang names and remap for Fabric.

The historical port already provided the Fabric registries, Create Fly integration, native bindings, moving levels, network bridge and the bulk of gameplay. This project pins inputs, rebuilds all four modules, preserves the gameplay IDs, separates restricted inputs, fixes defects discovered in play tests and adds regression tests. It retains Sable's plot lifecycle, physics engine, collisions and network synchronization.

| System | Verified behavior | Open coverage |
|---|---|---|
| Simulated | Assembly, disassembly, ticking, redstone, inventory, fall and reload of the same body, belt interaction, slope and edge collisions | Chunk eviction under load, many bodies, dimension changes, other mods |
| Create kinetics | Moved sources repopulate the kinetic graph. A motor lifts an assembled propeller. Four motors power wheel mounts after assembly. | Long networks, variable transmissions and stress limits |
| Aeronautics | Rotor reversal and upward motion, powered hot-air burner fills an envelope, positive lift and cooling after power removal, pressure and torque math, Levitite fluid behavior | Piloted flight and landing, fully assembled balloon lift, complete control and floating-block combinations |
| Offroad | Named tire and component retention, simulated transfers, four-wheel traction with supplied RPM and Create motors | Steering, suspension tuning, braking, terrain and sustained driving |
| Presentation | Client render loop, transformed skull block entities, structure loading for Ponder, recipe and registry initialization, belt rendering scenarios | Visual parity, every model, sound, UI and Ponder animation, optional renderer integrations |
| Multiplayer | Two simultaneous production clients tracking a fall, landing and disassembly, plus belt interaction and player and non-player synchronization | Online authentication, WAN conditions, simultaneous edits, heavy traffic and long sessions |

## Fixes driven by failing checks

* A loaded wheel mount lost the tire. The shared slot format now uses the registry-aware ItemStack codec, preserves components, checks counts and indices and honors simulated transfers.
* Shutting down in the same tick as disassembly hit “Body has been removed” while saving. The save mixin retires explicitly removed bodies via Sable's normal removal path before the chunk queue drains.
* An assembled propeller's speed fell to zero on tick two. Sable's block move skipped a Create callback, leaving the old source coordinates. The new move mixin clears stale kinetic state at destination coordinates and schedules Create propagation, including secondary kinetics.
* The server checks the assembler sender, loaded chunk, projected reach and permissions and rejects reentrant disassembly. Invalid buoyancy inputs cannot inject a non-finite impulse into the native solver. Further packet and inventory auditing remains necessary.

## Validation

The [validation directory](validation/) contains selected console lines, JUnit XML and the [earlier failures](validation/earlier-failures.txt). The test server and client profiles use disposable worlds. These results are local runs. GitHub Actions is configured for Windows and Ubuntu and has not executed remotely.

| Check | Result and limits |
|---|---|
| [Clean build](validation/run-14.txt) | **Passed** with Gradle build cache disabled, including all four modules and the combined JAR. Eighteen annotation processor warnings concern third-party mixin targets. Registry startup, remapped entrypoints and exercised mixins worked. Untouched paths may still have mapping defects. |
| [Unit tests](validation/balloon-tests.xml) | **4 passed**, 0 failures, errors or skips. Checked lift, moment arm, pressure gradient, invalid inputs and timestep subdivision. |
| [Rapier JNI](validation/run-14.txt) | **Passed** on Linux x86-64. Two fresh native scenes dropped a box from y=10 to y=4.984375476837158 in one simulated second with gravity −10. The archive includes Windows and aarch64 binaries. Only Linux x86-64 ran here. |
| [Server GameTests](validation/run-18.txt) | **83 of 83 passed** with test origin 1024 on X and Z. The [30,000-block run](validation/run-25.txt) also passed all 83. This includes 57 generated Ponder fixture checks, 18 functional tests, 7 vehicle tests and a baseline test. The structural checks do not establish visual parity. |
| [Graphical tests](validation/run-17.txt) | **Passed** with Xvfb and Mesa. All three Fabric client test entrypoints ran, covering transformed block-entity submission, rotated slope and thin-edge collisions, belt placement, carrying, discharge and non-player synchronization in integrated and dedicated worlds. |
| [Combined](validation/run-16.txt) and [split](validation/run-17.txt) production | **Passed** server and client startup for both layouts. The smoke client completed 20 post-load ticks. The full graphical GameTests use Loom's development runtime. |
| [Persistence and installer](validation/run-21.txt) | **Passed** the local build command, fixed-origin GameTests and three production boots. A falling body carrying 17 copper ingots and a redstone block saved at y=130.03038, reloaded with the same UUID at y=121.50133 and disassembled just before shutdown. The third boot found the restored cargo and no old body. All five packaging rejection tests passed. |
| [Two simultaneous players](validation/run-19.txt) | **Passed** on one [dedicated server](validation/two-clients.txt) and two independent production clients. Both saw the same body UUID, barrel and redstone, measured drops of 89.947 and 89.878 blocks and ended within 0.000255 blocks of the server position. Both confirmed body retirement and restored blocks. The test uses local files for test coordination and comparison. Sable carries world data over the actual loopback connections. |
| [Checkout without presentation assets](validation/run-22.txt) | **26 of 26 passed.** The independent checkout used no presentation inputs and generated zero Ponder fixtures, so these 26 overlap the full 83. Its gameplay JAR was byte-identical to the local build’s split gameplay JAR. The same five packaging tests passed. |
| Long distance | **[81 of 83 passed at origin 1,200,000](validation/run-23.txt).** Direct-drive and motor-driven tires both had positive velocity with effectively zero displacement after nine ticks. A [separate JNI diagnostic](validation/run-24.txt) reproduced loss of small movements in a free box without Minecraft, with zero displacement at Z=300,000, 600,000 and 1,200,000. This is consistent with native precision loss. Avoid distant vehicle use. No safe coordinate boundary has been established. |
| Pending | Windows, authenticated online multiplayer, remote latency, modpack compatibility, large fleet stress, prolonged chunk eviction and the user's survival world were not tested. |

The isolated test servers bind to loopback. Online profile, Realms and Yggdrasil requests failed in the cloud. Those expected offline-service errors were allowed in the smoke checks. The virtual display logged cursor and anisotropic filtering messages and a GLSL 4.60 capability error. Create Fly logged missing configuration files on first launch and wrote defaults. JEI was absent. Rendered tests reached their assertions and shut down, but real GPU, shader and optional mod combinations still need testing.

Use the commands in [README](../README.md) to reproduce the tests. Run the long-distance case with `./gradlew -PvanillaClientGameTest=true -PtestOrigin=1200000 :aeronautics:runGameTest`. Keep this failure separate from the default pass count. No changes were made to the live world.

## Installation and rollback

1. Stop the server normally. Copy the entire server directory, including all dimensions, region files, entity and player data, datapacks, configs and mods. Keep a second offline backup. Verify the copy boots on the original profile. Keep the original path out of reach of test servers.
2. Install JDK 21, Python 3.10 or later and Git. Read the Minecraft EULA before running the server tests. Only supply local assets you have permission to use. The pinned source revision is listed above. From a checkout, run `python3 tools/build_local.py --assets-from local/upstream --verify` on Linux or `py -3 tools\build_local.py --assets-from local\upstream --verify` on Windows if authorized to use the pinned assets. A separate authorized checkout containing the same commit can replace local/upstream. Detailed steps are in [README](../README.md).
3. Make fresh Minecraft 1.21.11 Fabric Loader 0.18.3 instances with Java 21 on both sides. Copy the **same three JARs** from the local installation directory into each mods directory. They are fabric-api-0.141.6+1.21.11.jar, create-fly-1.21.11-6.0.9-5.jar and create-aeronautics-4in1-fabric-1.21.11-1.0.0-alpha.1+mc1.21.11.jar. Allow native library loading from the game directory. Keep real server authentication enabled.
4. To use the shareable gameplay artifact, replace only the four-in-one file with both that artifact and local/aeronautics-local-1.0.0-alpha.1+mc1.21.11.jar. Never combine both layouts or add duplicate standalone Sable or Create modules.
5. Start with a disposable world. Test the backup on an isolated port with a whitelist only after that passes. Check cargo counts, passengers, chunk borders, disconnects and two full restarts. If anything goes wrong, stop and restore the whole snapshot. Removing the mod and continuing to save can destroy blocks.

## Rights and restrictions

The Simulated Team / The Creators of Aeronautics retain copyright. The MIT notice and exclusions are in [LICENSE.md](../LICENSE.md) and in the gameplay modules. The downloadable gameplay JAR includes the three gameplay namespaces and permitted data. All asset directories, icons, local compatibility implementations, Sable sources, native archives and upstream mod binaries are excluded from Git and the exported deliverables. The Gradle wrapper is Apache 2.0 build tooling. Sable by RyanHCode is subject to PolyForm Shield 1.0.0 including its noncompetition condition. Companion, Create Fly and the other inputs retain their own terms. Keep combined builds and local companions private. A private repository does not grant redistribution rights.

## Remaining engineering

1. Compare the pinned solver with a double-precision build or an origin-relative Sable implementation under the applicable licenses. Require agreement across bodies, terrain contacts, constraints and save transforms. Rerun the native sweep and both wheel fixtures at all tested origins.
2. Verify Windows x86-64 JNI and both launchers. Run a sustained two-pilot session with disconnects, chunk unloads, steering, braking, pilot controls, a fully flying balloon, landing and repeated disassembly. Stress simultaneous cargo edits and compare saved counts across restarts.
3. Diff upstream 1.3.0 against 1.3.3 and review later Fabric fixes individually against the pinned Minecraft mappings. Audit the inherited rendering exclusions and other control payloads. Retest on a disposable copy of the intended mod set before considering any live deployment.
