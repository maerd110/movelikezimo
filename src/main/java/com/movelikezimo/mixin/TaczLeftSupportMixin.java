package com.movelikezimo.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.movelikezimo.ProneHands;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.tacz.guns.util.RenderHelper", remap = false)
abstract class TaczLeftSupportMixin {
    @Inject(method = "renderFirstPersonArm(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;I)V",
            at = @At("HEAD"), require = 0)
    private static void movelikezimo$moveSupportHand(LocalPlayer player, HumanoidArm arm, PoseStack pose, int light,
                                                   CallbackInfo callback) {
        if (arm == HumanoidArm.LEFT) ProneHands.moveGunLeftArm(player, pose);
    }
}
