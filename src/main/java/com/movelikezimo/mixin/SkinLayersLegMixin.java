package com.movelikezimo.mixin;

import com.movelikezimo.SlideState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "dev.tr7zw.skinlayers.renderlayers.CustomLayerFeatureRenderer", remap = false)
abstract class SkinLayersLegMixin {
    @Redirect(method = "renderLayers(Lnet/minecraft/client/player/AbstractClientPlayer;Ldev/tr7zw/skinlayers/accessor/PlayerSettings;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;m_36170_(Lnet/minecraft/world/entity/player/PlayerModelPart;)Z"),
            require = 0, remap = false)
    private boolean movelikezimo$useKneeMesh(AbstractClientPlayer player, PlayerModelPart part) {
        if ((SlideState.get(player).active || SlideState.get(player).prone.active()) && (part == PlayerModelPart.LEFT_PANTS_LEG || part == PlayerModelPart.RIGHT_PANTS_LEG)) {
            return false;
        }
        return player.isModelPartShown(part);
    }
}
