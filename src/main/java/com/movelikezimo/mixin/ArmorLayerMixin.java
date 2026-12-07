package com.movelikezimo.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.movelikezimo.BodyPose;
import com.movelikezimo.SlideLegMesh;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import com.movelikezimo.SlideState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
abstract class ArmorLayerMixin {
    @Inject(method = {"renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;)V",
            "m_117118_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;)V"},
            at = @At("HEAD"), remap = false)
    private void movelikezimo$poseArmor(PoseStack pose, MultiBufferSource buffers, LivingEntity entity,
                                        EquipmentSlot slot, int light, HumanoidModel<?> model, CallbackInfo info) {
        if (entity instanceof Player player && (SlideState.get(player).active || SlideState.get(player).prone.active())
                && (slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET)) {
            boolean leggings = slot == EquipmentSlot.LEGS;
            var state = SlideState.get(player);
            if (state.prone.active()) {
                float partial = Minecraft.getInstance().getFrameTime();
                float pitch = Mth.lerp(partial, player.xRotO, player.getXRot());
                boolean slim = player instanceof AbstractClientPlayer client && "slim".equals(client.getModelName());
                SlideLegMesh.poseArmor(BodyPose.prone(player, partial, pitch, slim), leggings);
            } else {
                SlideLegMesh.resetArmor(leggings);
            }
            SlideLegMesh.setArmor(model, true, leggings);
        }
    }

    @Inject(method = {"renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;)V",
            "m_117118_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;)V"},
            at = @At("RETURN"), remap = false)
    private void movelikezimo$restoreArmor(PoseStack pose, MultiBufferSource buffers, LivingEntity entity,
                                           EquipmentSlot slot, int light, HumanoidModel<?> model, CallbackInfo info) {
        if (entity instanceof Player player && (SlideState.get(player).active || SlideState.get(player).prone.active())
                && (slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET)) {
            SlideLegMesh.setArmor(model, false, false);
        }
    }
}
