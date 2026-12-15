package dev.simulated_team.simulated.mixin.extra_kinetics;

import com.zurrtum.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.zurrtum.create.content.kinetics.base.KineticBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.simulated_team.simulated.util.extra_kinetics.ExtraKinetics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rebuild the Create graph after Sable has copied all block entities to their new coordinates. */
@Mixin(value = SubLevelAssemblyHelper.class, remap = false)
abstract class MovedKineticsMixin {
    @Inject(method = "markAndNotifyBlock", at = @At("HEAD"))
    private static void simulated$onPlotMove(Level level, BlockPos pos, LevelChunk chunk, BlockState oldState,
                                              BlockState state, int flags, int depth, CallbackInfo ci) {
        // Sable uses UPDATE_KNOWN_SHAPE, bypassing KineticBlock.updateIndirectNeighbourShapes.
        // The serialized source and network ID belong to the old level coordinates.
        if (level.isClientSide() || !state.hasBlockEntity()) return;
        var entity = level.getBlockEntity(pos);
        if (entity instanceof KineticBlockEntity kinetic) simulated$resetGraph(kinetic);
        if (entity instanceof ExtraKinetics extra && extra.getExtraKinetics() != null)
            simulated$resetGraph(extra.getExtraKinetics());
    }

    @Unique
    private static void simulated$resetGraph(KineticBlockEntity kinetic) {
        kinetic.clearKineticInformation();
        kinetic.updateSpeed = true;
        if (kinetic instanceof GeneratingKineticBlockEntity source) source.reActivateSource = true;
    }
}
