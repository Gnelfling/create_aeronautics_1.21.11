package dev.eriksonn.aeronautics.gametest.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.eriksonn.aeronautics.gametest.ClientSkullRenderGameTest;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.blockentity.state.SkullBlockRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;

@Mixin(SkullBlockRenderer.class)
abstract class SkullRenderProbe {
    @Inject(method = "submit(Lnet/minecraft/client/renderer/blockentity/state/SkullBlockRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V", at = @At("RETURN"))
    private void recordSubmission(SkullBlockRenderState state, PoseStack stack, SubmitNodeCollector collector,
                                  CameraRenderState camera, CallbackInfo callback) {
        if (!ClientSkullRenderGameTest.observing) return;
        if (ClientSkullRenderGameTest.submittedHeads.isEmpty())
            ClientSkullRenderGameTest.submittedHeads = new HashSet<>();
        ClientSkullRenderGameTest.submittedHeads.add(state.blockPos.immutable());
    }
}
