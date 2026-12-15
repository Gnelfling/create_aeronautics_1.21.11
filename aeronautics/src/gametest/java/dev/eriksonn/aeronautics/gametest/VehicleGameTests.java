package dev.eriksonn.aeronautics.gametest;

import com.zurrtum.create.AllBlocks;
import com.zurrtum.create.content.kinetics.motor.CreativeMotorBlock;
import com.zurrtum.create.content.kinetics.motor.CreativeMotorBlockEntity;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.ServerBalloon;
import dev.eriksonn.aeronautics.content.blocks.hot_air.hot_air_burner.HotAirBurnerBlockEntity;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlockEntity;
import dev.eriksonn.aeronautics.index.AeroBlocks;
import dev.ryanhcode.offroad.Offroad;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import dev.ryanhcode.offroad.index.OffroadBlocks;
import dev.ryanhcode.offroad.index.OffroadDataComponents;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.simulated_team.simulated.multiloader.inventory.ItemInfoWrapper;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.joml.Vector3d;

public final class VehicleGameTests {
    @GameTest(maxTicks = 30, skyAccess = true)
    public void cargoSurvivesAssemblyAndDisassembly(GameTestHelper helper) {
        var level = helper.getLevel();
        var here = new BlockPos(2, 2, 2);
        var start = helper.absolutePos(here);
        var goal = start.east(2);
        helper.setBlock(here, Blocks.BARREL.defaultBlockState());
        helper.setBlock(here.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        ((BarrelBlockEntity)level.getBlockEntity(start)).setItem(0, new ItemStack(Items.COPPER_INGOT, 17));
        var body = SubLevelAssemblyHelper.assembleBlocks(level, start,
                List.of(start, start.above()), new BoundingBox3i(start, start.above()));
        var plot = body.getPlot().getCenterBlock();
        helper.assertTrue(level.isEmptyBlock(start) && level.getBlockEntity(start) == null,
                Component.literal("Old barrel survived the move"));
        helper.assertTrue(level.hasNeighborSignal(plot), Component.literal("Plot lost redstone power"));
        helper.runAfterDelay(3, () -> {
            SimAssemblyHelper.disassembleSubLevel(level, body, plot, goal, Rotation.NONE, false);
            helper.assertTrue(level.getBlockEntity(plot) == null && level.isEmptyBlock(plot),
                    Component.literal("An inventory was left behind in storage"));
            var cargo = ((BarrelBlockEntity)level.getBlockEntity(goal)).getItem(0);
            helper.assertTrue(cargo.is(Items.COPPER_INGOT) && cargo.getCount() == 17,
                    Component.literal("Cargo changed during round trip"));
            helper.assertTrue(level.hasNeighborSignal(goal), Component.literal("Restored barrel lost power"));
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 20)
    public void poweredPropellerReversesThrust(GameTestHelper helper) {
        var pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, AeroBlocks.WOODEN_PROPELLER.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        var rotor = (BasePropellerBlockEntity)helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        rotor.setSpeed(64);
        rotor.tick();
        double first = rotor.getThrust();
        helper.assertTrue(rotor.isActive() && rotor.getAngle() != 0 && Double.isFinite(first) && first != 0,
                Component.literal("Kinetic input failed to turn the rotor"));
        rotor.setSpeed(-64);
        rotor.tick();
        helper.assertTrue(first * rotor.getThrust() < 0, Component.literal("Thrust failed to reverse"));
        helper.succeed();
    }

    @GameTest(maxTicks = 20)
    public void wheelMountPreservesTireComponent(GameTestHelper helper) {
        var pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, OffroadBlocks.WHEEL_MOUNT.getDefaultState());
        var mount = (WheelMountBlockEntity)helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        var tire = new ItemStack(BuiltInRegistries.ITEM.getValue(Offroad.path("tire")));
        var properties = tire.get(OffroadDataComponents.TIRE);
        helper.assertTrue(properties != null && properties.radius() > 0, Component.literal("No tire radius"));
        var inventory = mount.getInventory();
        var name = Component.literal("Left front");
        var plain = ItemInfoWrapper.generateFromStack(tire);
        tire.set(DataComponents.CUSTOM_NAME, name);
        helper.assertTrue(inventory.insertSlot(tire, 0, true).isEmpty() && inventory.isEmpty(),
                Component.literal("Simulated insert mutated inventory"));
        helper.assertTrue(inventory.insertSlot(tire, 1, false).getCount() == 1 && inventory.isEmpty(),
                Component.literal("Invalid slot accepted a tire"));
        helper.assertTrue(inventory.insertSlot(tire, 0, false).isEmpty(),
                Component.literal("Tire insert failed"));
        helper.assertTrue(inventory.extractGeneral(plain, 1, false) == 0,
                Component.literal("Extraction ignored custom components"));
        var registry = helper.getLevel().registryAccess();
        var data = inventory.write(registry);
        inventory.clearContent();
        inventory.read(registry, data);
        helper.assertTrue(properties.equals(mount.getHeldItem().get(OffroadDataComponents.TIRE))
                && name.equals(mount.getHeldItem().get(DataComponents.CUSTOM_NAME))
                && mount.getHeldItem().getCount() == 1, Component.literal("Tire changed after load"));
        helper.assertTrue(inventory.extractSlot(0, 2, true).getCount() == 1 && !inventory.isEmpty(),
                Component.literal("Simulated extract changed inventory"));
        helper.assertTrue(inventory.extractSlot(0, 2, false).getCount() == 1
                && inventory.extractSlot(0, 1, false).isEmpty(), Component.literal("Tire duplicated"));
        helper.succeed();
    }

    @GameTest(maxTicks = 60, skyAccess = true)
    public void createMotorLiftsAssembledRotor(GameTestHelper helper) {
        var level = helper.getLevel();
        var start = helper.absolutePos(new BlockPos(3, 4, 3));
        level.setBlockAndUpdate(start, AllBlocks.CREATIVE_MOTOR.defaultBlockState()
                .setValue(CreativeMotorBlock.FACING, Direction.UP));
        level.setBlockAndUpdate(start.above(), AeroBlocks.WOODEN_PROPELLER.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        var motor = (CreativeMotorBlockEntity)level.getBlockEntity(start);
        motor.generatedSpeed.setValue(-256);
        var body = SubLevelAssemblyHelper.assembleBlocks(level, start, List.of(start, start.above()),
                new BoundingBox3i(start, start.above()));
        var hub = body.getPlot().getCenterBlock();
        double initialY = body.logicalPose().position().y();
        helper.runAfterDelay(16, () -> {
            var rotor = (BasePropellerBlockEntity)level.getBlockEntity(hub.above());
            double velocity = RigidBodyHandle.of(body).getLinearVelocity(new Vector3d()).y;
            double rise = body.logicalPose().position().y() - initialY;
            helper.assertTrue(rotor != null && hub.equals(rotor.source) && rotor.isActive() && rotor.getScaledThrust() > 0
                            && velocity > 0 && rise > .05 && Double.isFinite(rise),
                    Component.literal("Rotor lift failed. dy=" + rise + " vy=" + velocity
                            + " rpm=" + (rotor == null ? "missing" : rotor.getSpeed())
                            + " thrust=" + (rotor == null ? "missing" : rotor.getScaledThrust())));
            body.markRemoved();
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40, skyAccess = true)
    public void drivenWheelsAccelerateOnSolidGround(GameTestHelper helper) {
        checkTraction(helper, false);
    }

    @GameTest(maxTicks = 40, skyAccess = true)
    public void createDriveSurvivesAssembly(GameTestHelper helper) {
        checkTraction(helper, true);
    }

    private void checkTraction(GameTestHelper helper, boolean powered) {
        var level = helper.getLevel();
        for (int x = 0; x < 7; ++x) for (int z = 0; z < 7; ++z)
            helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
        var center = helper.absolutePos(new BlockPos(3, 3, 3));
        var blocks = new java.util.ArrayList<BlockPos>();
        for (int dz = -1; dz <= 1; dz++) {
            var axle = center.south(dz);
            level.setBlockAndUpdate(axle, Blocks.IRON_BLOCK.defaultBlockState());
            blocks.add(axle);
            if (dz == 0) continue;
            for (var facing : List.of(Direction.WEST, Direction.EAST)) {
                if (powered) {
                    var drive = axle.relative(facing);
                    level.setBlockAndUpdate(drive, AllBlocks.CREATIVE_MOTOR.defaultBlockState()
                            .setValue(CreativeMotorBlock.FACING, facing));
                    var motor = (CreativeMotorBlockEntity)level.getBlockEntity(drive);
                    motor.generatedSpeed.setValue(32 * facing.getStepX());
                    blocks.add(drive);
                }
                var pos = axle.relative(facing, powered ? 2 : 1);
                level.setBlockAndUpdate(pos, OffroadBlocks.WHEEL_MOUNT.getDefaultState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
                var wheel = (WheelMountBlockEntity)level.getBlockEntity(pos);
                wheel.getInventory().setItem(0, new ItemStack(BuiltInRegistries.ITEM.getValue(Offroad.path("tire"))));
                blocks.add(pos);
            }
        }
        var body = SubLevelAssemblyHelper.assembleBlocks(level, center, blocks, BoundingBox3i.from(blocks));
        var hub = body.getPlot().getCenterBlock();
        var handle = RigidBodyHandle.of(body);
        // Direct RPM isolates tire traction. The second fixture relies solely on Create's network.
        for (int i = powered ? 8 : 1; i <= 8; i++) helper.runAfterDelay(i, () -> {
            for (int dx : new int[]{-1, 1}) for (int dz : new int[]{-1, 1}) {
                var shaft = hub.offset(dx, 0, dz);
                var wheel = (WheelMountBlockEntity)level.getBlockEntity(powered ? shaft.offset(dx, 0, 0) : shaft);
                helper.assertTrue(wheel != null && !wheel.getHeldItem().isEmpty(), Component.literal("Lost wheel"));
                if (powered) {
                    helper.assertTrue(shaft.equals(wheel.source) && wheel.getSpeed() == 32,
                            Component.literal("Missing drive at " + shaft + " speed=" + wheel.getSpeed()));
                } else {
                    wheel.setSpeed(32);
                }
            }
        });
        double z = body.logicalPose().position().z();
        helper.runAfterDelay(9, () -> {
            var velocity = handle.getLinearVelocity(new Vector3d());
            double moved = body.logicalPose().position().z() - z;
            helper.assertTrue(velocity.isFinite() && Math.abs(velocity.z) > .01 && Math.abs(moved) > .001,
                    Component.literal("No traction. dz=" + moved + " velocity=" + velocity));
            body.markRemoved();
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80, skyAccess = true)
    public void redstoneBurnerFillsAndCoolsEnvelope(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = new BlockPos(3, 2, 3);
        // An open-bottomed envelope with a 3 x 3 interior and a clear burner ray.
        for (int dy = 1; dy <= 4; dy++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (dy == 4 || Math.abs(dx) == 2 || Math.abs(dz) == 2)
                helper.setBlock(base.offset(dx, dy, dz), AeroBlocks.WHITE_ENVELOPE_BLOCK.getDefaultState());
        }
        helper.setBlock(base, AeroBlocks.HOT_AIR_BURNER.getDefaultState());
        helper.setBlock(base.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        var heater = (HotAirBurnerBlockEntity)level.getBlockEntity(helper.absolutePos(base));
        helper.runAfterDelay(25, () -> {
            if (!(heater.getBalloon() instanceof ServerBalloon balloon))
                throw helper.assertionException("No envelope found by the powered burner");
            double volume = balloon.getTotalFilledVolume();
            double lift = balloon.getTotalLift();
            helper.assertTrue(volume > 0 && volume <= balloon.getCapacity() && lift > 0 && Double.isFinite(lift),
                    Component.literal("Invalid buoyancy or fill volume"));
            helper.setBlock(base.below(), Blocks.AIR.defaultBlockState());
            helper.runAfterDelay(25, () -> {
                helper.assertTrue(!heater.canOutputGas() && balloon.getTotalLift() < lift
                                && balloon.getTotalFilledVolume() < volume,
                        Component.literal("Unpowered envelope failed to cool"));
                helper.succeed();
            });
        });
    }
}
