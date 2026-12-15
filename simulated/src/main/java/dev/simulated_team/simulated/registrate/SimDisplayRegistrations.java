package dev.simulated_team.simulated.registrate;

import dev.aeronautics_port.internal.registrate.builders.BlockBuilder;
import dev.aeronautics_port.internal.registrate.util.entry.RegistryEntry;
import dev.aeronautics_port.internal.registrate.util.nullness.NonNullUnaryOperator;
import com.zurrtum.create.api.behaviour.display.DisplaySource;
import com.zurrtum.create.api.behaviour.display.DisplayTarget;
import net.minecraft.world.level.block.Block;

public final class SimDisplayRegistrations {
    private SimDisplayRegistrations() {
    }

    public static <T extends Block, P> NonNullUnaryOperator<BlockBuilder<T, P>> displaySource(
            final RegistryEntry<DisplaySource, ? extends DisplaySource> source
    ) {
        return builder -> builder.onRegister(block -> DisplaySource.BY_BLOCK.add(block, source.get()));
    }

    public static <T extends Block, P> NonNullUnaryOperator<BlockBuilder<T, P>> displayTarget(
            final RegistryEntry<DisplayTarget, ? extends DisplayTarget> target
    ) {
        return builder -> builder.onRegister(block -> DisplayTarget.BY_BLOCK.register(block, target.get()));
    }
}
