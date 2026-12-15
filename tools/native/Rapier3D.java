// Isolated JNI test. Never put this class on a Minecraft classpath.
package dev.ryanhcode.sable.physics.impl.rapier;

import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import net.jpountz.lz4.LZ4FrameInputStream;

public final class Rapier3D {
    // Match the pinned bridge. JNI resolves symbols by fully qualified name.
    static native long initialize(double gx, double gy, double gz, double drag);
    static native void dispose(long scene);
    static native void tick(long scene, double dt);
    static native void step(long scene, double dt);
    static native void createBox(long scene, int id, double mass, double hx, double hy, double hz, double[] pose);
    static native void getPose(long scene, int id, double[] pose);
    static native void removeBox(long scene, int id);

    public static void main(String[] args) throws Exception {
        String os = System.getProperty("os.name").startsWith("Windows") ? "windows.dll" : "linux.so";
        String arch = System.getProperty("os.arch").equals("aarch64") ? "aarch64" : "x86_64";
        String name = "sable_rapier_" + arch + "_" + os;
        Path directory = Files.createTempDirectory("aero-jni-");
        directory.toFile().deleteOnExit();
        Path so = directory.resolve(name);
        Set<String> entries = new TreeSet<>();
        try (var input = new ZipInputStream(new LZ4FrameInputStream(Files.newInputStream(Path.of(args[0]))))) {
            for (ZipEntry e; (e = input.getNextEntry()) != null; ) {
                entries.add(e.getName());
                if (name.equals(e.getName())) Files.copy(input, so);
            }
        }
        System.out.println("Rapier archive " + entries);
        for (String platform : List.of("windows.dll", "linux.so"))
            if (!entries.contains("sable_rapier_x86_64_" + platform)) throw new AssertionError(platform);
        so.toFile().deleteOnExit();
        System.load(so.toAbsolutePath().toString());
        for (int run = 0; run < 2; run++) {
            long scene = initialize(0, -10, 0, 0);
            try {
                double[] pose = {0, 10, 0, 0, 0, 0, 1};
                createBox(scene, 1, 2, .5, .5, .5, pose);
                for (int i = 0; i < 20; i++) {
                    tick(scene, .05);
                    for (int j = 0; j < 4; j++) step(scene, .0125);
                }
                getPose(scene, 1, pose);
                if (!(Math.abs(pose[1] - 5) < .2 && Math.abs(pose[0]) + Math.abs(pose[2]) < 1e-7))
                    throw new AssertionError(Arrays.toString(pose));
                removeBox(scene, 1);
                System.out.println(name + " scene " + run + " after 1s: " + Arrays.toString(pose));
            } finally {
                dispose(scene);
            }
        }
        // Diagnostic only. Compare identical integration steps at different world origins.
        // No Minecraft ticks, terrain, networking or wheel code participates in this sweep.
        for (double origin : new double[]{0, 1024, 30_000, 100_000, 300_000, 600_000, 1_200_000}) {
            long scene = initialize(0, 0, 10, 0);
            try {
                double[] pose = {0, 10, origin, 0, 0, 0, 1};
                createBox(scene, 1, 2, .5, .5, .5, pose);
                for (int i = 0; i < 9; i++) {
                    tick(scene, .05);
                    for (int j = 0; j < 4; j++) step(scene, .0125);
                }
                getPose(scene, 1, pose);
                double dz = pose[2] - origin;
                System.out.println("Rapier origin=" + origin + " nine-tick dz=" + dz);
                if (!Double.isFinite(dz) || (origin <= 1024 && Math.abs(dz - 1.0125) > .05))
                    throw new AssertionError(Arrays.toString(pose));
                removeBox(scene, 1);
            } finally {
                dispose(scene);
            }
        }
    }
}
