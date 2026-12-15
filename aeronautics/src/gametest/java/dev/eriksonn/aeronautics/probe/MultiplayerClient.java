package dev.eriksonn.aeronautics.probe;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.UUID;

import static dev.eriksonn.aeronautics.probe.MultiplayerTest.*;

public final class MultiplayerClient implements ClientModInitializer {
    private UUID seen;
    private double peak = Double.NEGATIVE_INFINITY;
    private boolean ready, matched, done;
    private final String name = System.getProperty("aeronautics.observer");

    @Override public void onInitializeClient() {
        if (name == null) return;
        if (!name.equals("A") && !name.equals("B")) throw new IllegalArgumentException(name);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            try {
                observe(client);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    private void observe(Minecraft client) throws IOException {
        var level = client.level;
        if (done || level == null || client.player == null) return;
        var bodies = SubLevelContainer.getContainer(level);
        if (bodies == null) return;
        if (!ready && level.players().size() == 2 && client.screen == null) {
            signal(name + "-ready", client.player.getUUID().toString());
            ready = true;
        }
        if (!ready) return;
        if (matched) {
            if (bodies.getLoadedCount() != 0 || !level.getBlockState(END).is(Blocks.BARREL)
                    || !level.getBlockState(END.above()).is(Blocks.REDSTONE_BLOCK)) return;
            LoggerFactory.getLogger("MultiplayerClient").info("AERONAUTICS_OBSERVER_{}_OK {}", name, seen);
            signal(name + "-done", seen.toString());
            done = true;
            client.stop();
            return;
        }
        if (bodies.getLoadedCount() != 1) return;
        var body = bodies.getAllSubLevels().getFirst();
        var center = body.getPlot().getCenterBlock();
        if (!level.getBlockState(center).is(Blocks.BARREL)
                || !level.getBlockState(center.above()).is(Blocks.REDSTONE_BLOCK)) return;
        if (seen == null) seen = body.getUniqueId();
        if (!seen.equals(body.getUniqueId())) throw new IllegalStateException("Body changed identity");
        var p = body.logicalPose().position();
        if (!p.isFinite()) throw new IllegalStateException("Non-finite transform");
        peak = Math.max(peak, p.y());
        if (!Files.exists(flag("landed"))) return;
        String[] reference = Files.readString(flag("landed")).split(" ");
        if (!seen.toString().equals(reference[0])) throw new IllegalStateException("Body UUID differs");
        double error = p.distance(Double.parseDouble(reference[1]), Double.parseDouble(reference[2]),
                                  Double.parseDouble(reference[3]));
        if (error > .25) return;
        double drop = peak - p.y();
        if (drop < 3) throw new IllegalStateException("Missed body motion, drop=" + drop);
        LoggerFactory.getLogger("MultiplayerClient").info("Observer {} matched {} drop={} error={}", name, seen, drop, error);
        signal(name + "-matched", seen.toString());
        matched = true;
    }
}
