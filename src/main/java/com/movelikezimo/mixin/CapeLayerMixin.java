package com.movelikezimo.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.movelikezimo.SlideState;
import com.movelikezimo.BodyPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

@Mixin(CapeLayer.class)
abstract class CapeLayerMixin extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    @Unique private static final Field movelikezimo$cloakPart =
            ObfuscationReflectionHelper.findField(PlayerModel.class, "f_103373_");

    protected CapeLayerMixin(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Inject(method = {
            "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",
            "m_6494_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V"
    }, at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource;getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource;m_6299_(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;")
    }, remap = false)
    private void movelikezimo$anchorCape(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                                        float swing, float amount, float partial, float age, float yaw, float pitch,
                                        CallbackInfo info) throws IllegalAccessException {
        var state = SlideState.get(player);
        if (!state.active && !state.prone.active()) return;

        var model = getParentModel();
        var cloak = (ModelPart) movelikezimo$cloakPart.get(model);
        // Replace the cape layer's standing transform inside its own push/pop pair.
        pose.popPose();
        pose.pushPose();
        model.body.translateAndRotate(pose);
        float back = player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? 2.3f : 3.2f;
        pose.translate(0, 0, back / 16);
        // Keep the cloth nearly parallel to the back when hips and shoulders reach the floor.
        float tilt = state.prone.active() ? -4 - 7 * BodyPose.support(state.prone.progress(partial)) : 138;
        pose.mulPose(Axis.XP.rotationDegrees(tilt));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        // Cancel the vanilla cloak pivot offset for this draw without modifying the shared model.
        pose.translate(-cloak.x / 16, -cloak.y / 16, -cloak.z / 16);
    }
}
