package dev.eriksonn.aeronautics.probe;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

/** Two real clients. Side files are test barriers and comparison data only. */
public final class MultiplayerTest implements DedicatedServerModInitializer {
    static final BlockPos START = new BlockPos(8, 30, 8);
    static final BlockPos END = new BlockPos(8, -57, 8);
    private int ticks, readyTicks, landedTicks;
    private ServerSubLevel body;
    private boolean disassembled;

    static Path flag(String name) {
        return Path.of(System.getProperty("aeronautics.multiplayer")).resolve(name);
    }

    static void signal(String name, String value) throws IOException {
        Path temp = Files.writeString(flag(name + ".part"), value);
        Files.move(temp, flag(name), StandardCopyOption.ATOMIC_MOVE);
    }

    private boolean both(String phase) {
        return Files.exists(flag("A-" + phase)) && Files.exists(flag("B-" + phase));
    }

    @Override public void onInitializeServer() {
        if (System.getProperty("aeronautics.multiplayer") == null) return;
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                tick(server);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    private void tick(MinecraftServer server) throws IOException {
        var level = server.overworld();
        if (++ticks == 1) {
            String id = UUID.fromString(System.getProperty("aeronautics.disposable")).toString();
            if (!server.getWorldPath(LevelResource.ROOT).toRealPath()
                    .equals(Path.of("test-" + id).toAbsolutePath().normalize()))
                throw new IllegalStateException("Unexpected test world");
            signal("listening", id);
        }
        if (ticks > 6000) throw new IllegalStateException("Two-client synchronization timed out");
        if (disassembled) {
            if (!both("done")) return;
            if (SubLevelContainer.getContainer(level).getLoadedCount() != 0
                    || !level.getBlockState(END).is(Blocks.BARREL) || !level.hasNeighborSignal(END))
                throw new IllegalStateException("Body retirement or redstone restoration failed");
            LoggerFactory.getLogger("MultiplayerTest").info("AERONAUTICS_TWO_PLAYERS_OK {}", body.getUniqueId());
            server.halt(false);
            return;
        }
        if (server.getPlayerCount() != 2 || !both("ready")) return;
        if (++readyTicks < 40) return;
        if (body == null) {
            level.setBlockAndUpdate(START, Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(START.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            body = SubLevelAssemblyHelper.assembleBlocks(level, START, List.of(START, START.above()),
                    new BoundingBox3i(START, START.above()));
            return;
        }
        double y = body.logicalPose().position().y();
        if (!Double.isFinite(y) || y < -62) throw new IllegalStateException("Fell through ground");
        if (y > -55 || ++landedTicks < 30) return;
        if (landedTicks == 30) {
            var p = body.logicalPose().position();
            signal("landed", body.getUniqueId() + " " + p.x() + " " + p.y() + " " + p.z());
            LoggerFactory.getLogger("MultiplayerTest").info("Body landed {} {}", body.getUniqueId(), p);
        }
        if (!both("matched")) return;
        SimAssemblyHelper.disassembleSubLevel(level, body, body.getPlot().getCenterBlock(), END, Rotation.NONE, false);
        disassembled = true;
    }
}
