package dev.simulated_team.simulated.mixin.storage;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = SubLevelHoldingChunkMap.class, remap = false)
abstract class SubLevelSaveMixin {
    @Shadow @Final private ServerSubLevelContainer container;

    // The last server tick can disassemble a body after Sable's removal pass.
    // Retire only explicitly removed bodies before saveAll drains chunk unloads.
    // Use the normal removal path so the old on-disk pointer is deleted as well.
    @Inject(method = "saveAll", at = @At("HEAD"))
    private void simulated$finishRemovals(CallbackInfo ci) {
        for (var body : List.copyOf(container.getAllSubLevels())) {
            if (body.isRemoved() && container.getSubLevel(body.getUniqueId()) == body) {
                container.removeSubLevel(body, SubLevelRemovalReason.REMOVED);
            }
        }
    }
}
