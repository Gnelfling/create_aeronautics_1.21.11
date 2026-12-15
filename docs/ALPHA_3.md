# Fabric 1.21.11 alpha 3

**Use the setup ZIP for a fresh install.** This is an unofficial port. Back up your whole server offline and use a disposable test world. The large-coordinate vehicle limitation from alpha 1 remains.

## Windows installation

1. Install Java 21 and Fabric Loader 0.20.1 for Minecraft Java 1.21.11. Make sure Java 21 is on PATH or JAVA_HOME. Both clients and servers use Fabric.
2. Download the file ending in **setup.zip** from [the prerelease](https://github.com/Gnelfling/create_aeronautics_1.21.11/releases/tag/v1.0.0-alpha.3-mc1.21.11). Extract the entire ZIP into a new folder.
3. Run **Install-Windows.cmd**. Confirm only if you have permission to use the pinned upstream resources. The script downloads the dependencies and builds the local resource JAR. The terminal equivalent on Windows or Linux is `java -jar Install.jar --authorized-assets`.
4. Use the **five files** in `installed/mods` in each new test instance. Keep Install.jar outside Minecraft. Retire older Aeronautics files first and avoid duplicate copies of any bundled libraries. The installer never modifies your game directory.
5. On subsequent compatible updates, replace the old four-in-one JAR with the new one. Rerun the setup in a fresh folder if the pinned dependencies or resources change. No local build is needed.

| Component | Pin |
|---|---|
| Java / Minecraft / Fabric Loader | 21 / 1.21.11 / 0.20.1 |
| Fabric API | 0.141.7+1.21.11 |
| Create Fly | 1.21.11-6.0.9-5 including Ponder and Flywheel |
| Forge Config API Port **Fabric edition** | 21.11.1 |
| Four-in-one | Aeronautics, Simulated and Offroad 1.0.0-alpha.3+mc1.21.11, Sable 2.0.3-fabric.1.21.11-port |
| Other bundled libraries | Sable Companion common 1.6.0, MixinExtras 0.5.5, Energy 4.2.0, LZ4 Java 1.11.0, Maven Artifact 3.8.5 |
| Local resources | LyXith/create-aeronautics-fly at 69001da85abeeac0578fac78e55705f1ca7970e6 |

## Fixes in alpha 3

1. **Create adapter isolation (Steam ’n’ Rails conflict):** Steam ’n’ Rails `0.1.5j-beta+fabric-mc1.21.11` ships 12 overlapping `com.zurrtum.create.*` adapter classes (including `CreateRegistrate` extending the original `com.tterrag.registrate.AbstractRegistrate`), causing `NoSuchMethodError` on `defaultCreativeTab` when loaded ahead of Aeronautics. All 23 vendored `com.zurrtum.create.*` adapter classes in `simulated` and all references across `simulated`, `offroad`, and `aeronautics` are now isolated under `dev.aeronautics_port.internal.create.*`. `RegistrateRecipeProvider` also replaces its compile-only Porting Lib `Tags.Items.RODS_WOODEN` reference with `AllTags.commonItemTag("rods/wooden")`.
2. **Fabric Loader 0.20.1 / Mixin 0.17 refmap quantifier fix:** Mixin 0.17’s legacy annotation processor emits `{,1}:` single-match quantifiers on `FIELD` target selectors, hiding `ordinal = 1` matches in `NixieTubeBlockMixin` and `RedstoneLinkBlockMixin`. Root `build.gradle` strips `{,1}:` from generated refmaps for all four modules (`aeronautics`, `simulated`, `offroad`, `sable`), and `tools/release.py` rejects any refmap containing `{,1}:`.
3. **Production propeller & tag-provider remap bridges (`AbstractMethodError` fix):** In remapped intermediary production JARs, `BlockEntity.getLevel()` / `getBlockPos()` remap to `method_10997` / `method_11016`, while `dev.ryanhcode.sable.api.block.propeller.BlockEntityPropeller` keeps unremapped `getLevel()` / `getBlockPos()` because it does not extend `BlockEntity`. This caused an `AbstractMethodError` whenever an assembled propeller generated thrust in production. Post-remap synthetic bridge methods are now injected on `BasePropellerBlockEntity`, `PropellerBearingBlockEntity`, and `RegistrateTagsProvider` (`contentsGetter` -> `method_49662`).
4. **Bytecode linkage & production gameplay verification:** Added `tools/Linkage.java` (auditing class/field/method linkage, duplicates, and concrete-class interface implementations across intermediary bytecode) and expanded `PersistenceTest` to verify Mixin application on `NixieTubeBlock`/`RedstoneLinkBlock` plus live Create-motor wooden-propeller lift in production. `AeronauticsFabricClient` now requires reaching `TitleScreen` during client smoke tests.

## Verification record (Windows x86-64, JDK 21)

- **Bytecode linkage audit (`tools/Linkage.java`):** 21,344 loaded classes, 1,998 audited classes across `aeronautics`, `simulated`, `offroad`, and `sable`, **0 duplicates, 0 errors** in both classpath orders against Minecraft 1.21.11 intermediary, Fabric Loader `0.20.1`, Fabric API `0.141.7+1.21.11`, Create Fly `1.21.11-6.0.9-5`, Forge Config API Port `21.11.1`, Steam ’n’ Rails `0.1.5j-beta`, Create: Dragons Plus `1.11.4-p2`, Create: Enchantment Industry `2.5.2-c`, Create: Ultimate Factory `2.2.4`, and Sodium `0.8.15`.
- **Unit, JNI, packaging, and server GameTests:** Passed `build`, `build4In1Jar`, `releaseSources`, `testRapier`, `test_distribution.py`, `test_release.py`, and all 26 required server GameTests.
- **Installer & standalone production suite:** `Install.jar --authorized-assets` verified 1,540 pinned resources. Passed `runProductionServerSmoke`, `runProductionClientSmoke` (`TitleScreen`), `runProductionSave` (`AERONAUTICS_ROTOR_LIFT_OK dy=5.21 vy=15.59`), `runProductionReload`, and `runProductionVerify` with synthetic competing `NonNullSupplier` and `CreateRegistrate` fixtures, plus `-PsplitBundle :aeronautics:runProductionServerSmoke`.
- **Five-addon production matrix (both classpath orders):** Passed `runProductionServerSmoke`, `runProductionClientSmoke` (with Sodium `0.8.15`), and three-boot `runProductionVerify` + live rotor lift with `railways-0.1.5j-beta`, `create-dragons-plus 1.11.4-p2`, `create-enchantment-industry 2.5.2-c`, `create-ultimate-factory 2.2.4`, and `sodium 0.8.15` loaded both before (`extrasFirst=true`) and after (`extrasFirst=false`) Aeronautics.
- **Two-client graphical production multiplayer (`tools/multiplayer.py`):** Passed both on the standalone release profile and with all five add-ons loaded ahead of Aeronautics (`AERONAUTICS_TWO_PLAYERS_OK`, `AERONAUTICS_OBSERVER_A_OK`, `AERONAUTICS_OBSERVER_B_OK`, landing agreement `error=2.55E-4`).
