package dev.eriksonn.aeronautics.probe;

import com.zurrtum.create.AllBlocks;
import com.zurrtum.create.content.kinetics.motor.CreativeMotorBlock;
import com.zurrtum.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.zurrtum.create.content.redstone.link.RedstoneLinkBlock;
import com.zurrtum.create.content.redstone.nixieTube.NixieTubeBlock;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlockEntity;
import dev.eriksonn.aeronautics.index.AeroBlocks;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;
import org.joml.Vector3d;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** Test-only mod in its own JAR. It never enters the distribution. */
public final class PersistenceTest implements ModInitializer {
    private static final BlockPos START = new BlockPos(8, 130, 8);
    private static final BlockPos ROTOR_START = new BlockPos(24, 130, 8);
    private int ticks;
    private UUID expected;
    private UUID rotorId;
    private double rotorStartY;
    private boolean rotorVerified;
    private Path checkpoint;
    private boolean reload;

    private static String probeFixture(String className) {
        try {
            Class<?> cls = Class.forName(className);
            try {
                return String.valueOf(cls.getMethod("fixture").invoke(null));
            } catch (NoSuchMethodException e) {
                return "external:" + cls.getProtectionDomain().getCodeSource().getLocation();
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Expected competing class on classpath: " + className, e);
        }
    }

    @Override public void onInitialize() {
        var collision = probeFixture("com.tterrag.registrate.util.nullness.NonNullSupplier");
        var createCollision = probeFixture("com.zurrtum.create.foundation.data.CreateRegistrate");
        LoggerFactory.getLogger("PersistenceTest").info("AERONAUTICS_COLLISION_FIXTURE {} {}", collision, createCollision);
        // Exercise Mixin application on Create redstone blocks (verifies Mixin 0.17 refmap fix).
        require(NixieTubeBlock.class != null && RedstoneLinkBlock.class != null, "Missing Create redstone classes");
        if (System.getProperty("aeronautics.disposable") == null || System.getProperty("aeronautics.multiplayer") != null) return;
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                check(server);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static void checkCargo(ServerLevel level, BlockPos at) {
        var barrel = (BarrelBlockEntity)level.getBlockEntity(at);
        require(barrel != null, "Missing barrel at " + at);
        var stack = barrel.getItem(0);
        require(stack.is(Items.COPPER_INGOT) && stack.getCount() == 17, "Cargo changed");
    }

    private void check(MinecraftServer server) throws IOException {
        var level = server.overworld();
        var bodies = SubLevelContainer.getContainer(level);
        if (++ticks == 1) {
            String id = UUID.fromString(System.getProperty("aeronautics.disposable")).toString();
            Path root = server.getWorldPath(LevelResource.ROOT).toRealPath();
            require(root.equals(Path.of("test-" + id).toAbsolutePath().normalize()), "Unexpected world path");
            checkpoint = root.resolve("probe.uuid");
            reload = Boolean.getBoolean("aeronautics.reload");
            level.setChunkForced(0, 0, true);
            level.setChunkForced(1, 0, true);
            level.getChunkAt(START);
            level.getChunkAt(ROTOR_START);
            if (reload) expected = UUID.fromString(Files.readString(checkpoint));
        }
        if (!reload && ticks == 10) {
            require(level.isEmptyBlock(START) && level.isEmptyBlock(START.above()), "Occupied test space");
            level.setBlockAndUpdate(START, Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(START.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            ((BarrelBlockEntity)level.getBlockEntity(START)).setItem(0, new ItemStack(Items.COPPER_INGOT, 17));
            var body = SubLevelAssemblyHelper.assembleBlocks(level, START, List.of(START, START.above()),
                    new BoundingBox3i(START, START.above()));
            expected = body.getUniqueId();
            Files.writeString(checkpoint, expected.toString());

            // Also verify Aeronautics Create-motor + wooden propeller rotor lift in production.
            level.setBlockAndUpdate(ROTOR_START, AllBlocks.CREATIVE_MOTOR.defaultBlockState()
                    .setValue(CreativeMotorBlock.FACING, Direction.UP));
            level.setBlockAndUpdate(ROTOR_START.above(), AeroBlocks.WOODEN_PROPELLER.getDefaultState()
                    .setValue(BlockStateProperties.FACING, Direction.UP));
            ((CreativeMotorBlockEntity)level.getBlockEntity(ROTOR_START)).generatedSpeed.setValue(-256);
            var rotorBody = SubLevelAssemblyHelper.assembleBlocks(level, ROTOR_START,
                    List.of(ROTOR_START, ROTOR_START.above()), new BoundingBox3i(ROTOR_START, ROTOR_START.above()));
            rotorId = rotorBody.getUniqueId();
            rotorStartY = rotorBody.logicalPose().position().y();
        }
        if (!reload && !rotorVerified && rotorId != null && ticks >= 26
                && bodies.getSubLevel(rotorId) instanceof ServerSubLevel rotorBody) {
            BlockPos hub = rotorBody.getPlot().getCenterBlock();
            var rotor = (BasePropellerBlockEntity)level.getBlockEntity(hub.above());
            double vy = RigidBodyHandle.of(rotorBody).getLinearVelocity(new Vector3d()).y;
            double rise = rotorBody.logicalPose().position().y() - rotorStartY;
            require(rotor != null && hub.equals(rotor.source) && rotor.isActive() && rotor.getScaledThrust() > 0
                    && vy > 0 && rise > .05 && Double.isFinite(rise),
                    "Production rotor lift failed dy=" + rise + " vy=" + vy);
            LoggerFactory.getLogger("PersistenceTest").info("AERONAUTICS_ROTOR_LIFT_OK {} dy={} vy={}", rotorId, rise, vy);
            rotorBody.markRemoved();
            rotorVerified = true;
        }
        if (Boolean.getBoolean("aeronautics.verify")) {
            if (ticks < 60) return;
            require(bodies.getSubLevel(expected) == null && bodies.getLoadedCount() == 0,
                    "Disassembled body reappeared after restart");
            checkCargo(level, START.east(3));
            require(level.isEmptyBlock(START), "Original barrel reappeared");
            level.setChunkForced(0, 0, false);
            level.setChunkForced(1, 0, false);
            LoggerFactory.getLogger("PersistenceTest").info("AERONAUTICS_VERIFY_OK {}", expected);
            server.halt(false);
            return;
        }
        if (ticks > 200) throw new IllegalStateException("Body never reloaded: " + expected);
        if (ticks < 28 || (!reload && !rotorVerified) || !(bodies.getSubLevel(expected) instanceof ServerSubLevel body)) return;
        BlockPos plot = body.getPlot().getCenterBlock();
        checkCargo(level, plot);
        require(level.isEmptyBlock(START), "Original inventory still present");
        require(level.hasNeighborSignal(plot), "Redstone signal missing");
        double y = body.logicalPose().position().y();
        require(Double.isFinite(y) && y < START.getY() + .49, "Body failed to fall: " + y);
        if (reload) {
            var destination = START.east(3);
            SimAssemblyHelper.disassembleSubLevel(level, body, plot, destination, Rotation.NONE, false);
            checkCargo(level, destination);
            require(level.getBlockEntity(plot) == null, "Duplicate barrel on plot");
            level.setChunkForced(0, 0, false);
            level.setChunkForced(1, 0, false);
        }
        LoggerFactory.getLogger("PersistenceTest").info("AERONAUTICS_{}_OK {} y={}",
                reload ? "RELOAD" : "SAVE", expected, y);
        server.halt(false);
    }
}
