package com.movelikezimo.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.movelikezimo.SlideState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import com.movelikezimo.BodyPose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PlayerRenderer.class, priority = 1500)
abstract class PlayerRendererMixin {
    @Inject(method = {"setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V",
            "m_7523_(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V"},
            at = @At("HEAD"), cancellable = true, remap = false)
    private void movelikezimo$groundedPose(AbstractClientPlayer player, PoseStack pose, float age,
                                           float bodyYaw, float partial, CallbackInfo result) {
        var state = SlideState.get(player);
        if (!state.active && !state.prone.active()) return;
        // Let other animations pose the weapon arm without moving the entire sliding model off its floor contact.
        float lookYaw = BodyPose.groundYaw(player, partial);
        pose.mulPose(Axis.YP.rotationDegrees(180 - lookYaw));
        result.cancel();
    }
}
