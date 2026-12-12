package com.movelikezimo.mixin;

import com.movelikezimo.BodyPose;
import com.movelikezimo.SlideLegMesh;
import net.minecraft.client.player.AbstractClientPlayer;
import com.movelikezimo.SlidePose;
import com.movelikezimo.SlideState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
    @Unique private boolean movelikezimo$posed;

    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"},
            at = @At("HEAD"), remap = false)
    private void movelikezimo$restore(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch, CallbackInfo info) {
        if (!movelikezimo$posed) return;
        movelikezimo$posed = false;
        var model = (PlayerModel<?>) (Object) this;
        model.head.resetPose();
        model.body.resetPose();
        model.rightArm.resetPose();
        model.leftArm.resetPose();
        model.rightLeg.resetPose();
        model.leftLeg.resetPose();
        SlideLegMesh.set(model.leftLeg, null);
        SlideLegMesh.set(model.leftPants, null);
        SlideLegMesh.set(model.rightLeg, null);
        SlideLegMesh.set(model.rightPants, null);
    }

    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"},
            at = @At("RETURN"), remap = false)
    private void movelikezimo$pose(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch, CallbackInfo info) {
        // PlayerRenderer also uses setupAnim for first-person hands with a zero animation clock.
        if (age == 0 || !(entity instanceof Player player)) return;
        var state = SlideState.get(player);
        if (!state.active && !state.prone.active()) return;
        movelikezimo$posed = true;
        var model = (PlayerModel<?>) (Object) this;
        float partial = Mth.clamp(age - player.tickCount, 0, 1);
        float aim = Mth.lerp(partial, player.xRotO, player.getXRot());
        boolean slim = player instanceof AbstractClientPlayer client && "slim".equals(client.getModelName());
        if (state.prone.active()) {
            var parts = BodyPose.prone(player, partial, aim, slim);
            SlideLegMesh.place(model.head, parts.get(0));
            SlideLegMesh.place(model.body, parts.get(1));
            SlideLegMesh.place(model.rightArm, parts.get(2));
            SlideLegMesh.place(model.leftArm, parts.get(3));
            SlideLegMesh.place(model.rightLeg, parts.get(4));
            SlideLegMesh.place(model.leftLeg, parts.get(6));
            SlideLegMesh.poseSkin(parts);
        } else {
            SlideLegMesh.resetSkin();
            movelikezimo$applySlide(model, aim, slim);
        }
        movelikezimo$splitLegs(model, player);
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
    }

    @Unique
    private void movelikezimo$applySlide(PlayerModel<?> model, float aim, boolean slim) {
        SlideLegMesh.place(model.head, SlidePose.head(aim));
        SlideLegMesh.place(model.body, SlidePose.BODY);
        SlideLegMesh.place(model.rightLeg, SlidePose.RIGHT_THIGH);
        SlideLegMesh.place(model.leftLeg, SlidePose.LEFT_THIGH);
        // Preserve the animation supplied by TaCZ or another renderer on the weapon arm.
        var shoulder = SlidePose.RIGHT_SHOULDER;
        model.rightArm.setPos((float) shoulder.x, (float) shoulder.y, (float) shoulder.z);
        SlideLegMesh.place(model.leftArm, SlidePose.leftArm(slim));
    }

    @Unique
    private void movelikezimo$splitLegs(PlayerModel<?> model, Player player) {
        SlideLegMesh.set(model.leftLeg, SlideLegMesh.LEFT_SKIN);
        model.leftPants.visible = model.leftLeg.visible && player.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
        SlideLegMesh.setPants(model.leftPants, SlideLegMesh.LEFT_PANTS);
        SlideLegMesh.set(model.rightLeg, SlideLegMesh.RIGHT_SKIN);
        model.rightPants.visible = model.rightLeg.visible && player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
        SlideLegMesh.setPants(model.rightPants, SlideLegMesh.RIGHT_PANTS);
    }
}
