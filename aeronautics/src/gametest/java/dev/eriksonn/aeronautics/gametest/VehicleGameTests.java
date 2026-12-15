package dev.eriksonn.aeronautics.gametest;

import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlockEntity;
import dev.eriksonn.aeronautics.index.AeroBlocks;
import dev.ryanhcode.offroad.Offroad;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import dev.ryanhcode.offroad.index.OffroadBlocks;
import dev.ryanhcode.offroad.index.OffroadDataComponents;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import dev.simulated_team.simulated.multiloader.inventory.ItemInfoWrapper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;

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
                .setValue(BlockStateProperties.FACING, net.minecraft.core.Direction.UP));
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
}
