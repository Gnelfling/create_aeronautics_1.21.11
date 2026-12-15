package dev.eriksonn.aeronautics.gametest.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.gametest.framework.GameTestServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Use reproducible coordinates for sub-block displacement measurements. Test mod only. */
@Mixin(GameTestServer.class)
abstract class GameTestPositionMixin {
    @ModifyExpressionValue(method = "startTests", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;nextIntBetweenInclusive(II)I"), require = 2)
    private int aeronautics$testOrigin(int original) {
        return Integer.getInteger("aeronautics.testOrigin", 1024);
    }
}
