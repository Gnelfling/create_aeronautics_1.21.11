## Unofficial Fabric alpha 2 for Minecraft Java 1.21.11

**Windows users should download Aeronautics-Fabric-1.21.11-alpha.2-setup.zip.** Extract everything and double-click **Install-Windows.cmd**. Approve local use of the pinned presentation resources only if authorized. Copy all five files from installed/mods into a clean test instance. Repeat on the server and clients. With a Java 21 terminal, the equivalent command is `java -jar Install.jar --authorized-assets`.

The ZIP already contains the four-in-one JAR. The standalone release JAR is for existing matching profiles. Do not use both copies. No Gradle, Git or compilation is required.

### Requirements
- Minecraft Java 1.21.11, Fabric Loader 0.18.3 and Java 21.
- The installer fetches Fabric API 0.141.6+1.21.11, Create Fly 1.21.11-6.0.9-5 including Ponder and Flywheel, and Forge Config API Port 21.11.1 **for Fabric**.
- The bundle includes Simulated, Aeronautics and Offroad 1.0.0-alpha.2+mc1.21.11 plus Sable 2.0.3-fabric.1.21.11-port, Sable Companion common 1.6.0, Energy 4.2.0, MixinExtras 0.5.5, LZ4 Java 1.11.0 and Maven Artifact 3.8.5.
- Local presentation assets come from pinned revision 69001da85abeeac0578fac78e55705f1ca7970e6. Keep them local. Sable is subject to PolyForm Shield 1.0.0. Library notices and matching compatibility sources are inside the JAR.

### Bootstrap fix
The three gameplay initializers now use JVM lazy holders, and the bundled Registrate implementation uses an isolated namespace. This prevents a conflicting NonNullSupplier.lazy signature during startup. The production profile passed client startup and three dedicated-server world boots with an incompatible test class in the server probe. The full local server suite passed 83/83 at the default location.

**Experimental.** Make a complete offline backup first. Use disposable worlds. Far-coordinate wheel displacement remains unreliable. Testing used Linux x86-64, a virtual display and offline loopback servers. The Windows wrapper and arbitrary modpacks remain unverified.

[Installation and validation](https://github.com/Gnelfling/create_aeronautics_1.21.11/blob/main/docs/ALPHA_2.md)
