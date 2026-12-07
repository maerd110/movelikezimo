package com.movelikezimo.mixin;

import com.movelikezimo.SlideState;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class PlayerMixin implements SlideState.Holder {
    @Unique private final SlideState movelikezimo$state = new SlideState();

    @Override public SlideState movelikezimo$slideState() {
        return movelikezimo$state;
    }

    @Inject(method = {"getDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;",
            "m_6972_(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;"},
            at = @At("HEAD"), cancellable = true, remap = false)
    private void movelikezimo$dimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> result) {
        if (!movelikezimo$groundPose(pose)) return;
        if (movelikezimo$state.active) result.setReturnValue(SlideState.SIZE);
        else if (movelikezimo$state.prone.active()) result.setReturnValue(movelikezimo$state.prone.dimensions());
    }

    @Inject(method = {"getStandingEyeHeight(Lnet/minecraft/world/entity/Pose;Lnet/minecraft/world/entity/EntityDimensions;)F",
            "m_6431_(Lnet/minecraft/world/entity/Pose;Lnet/minecraft/world/entity/EntityDimensions;)F"},
            at = @At("HEAD"), cancellable = true, remap = false)
    private void movelikezimo$eyeHeight(Pose pose, EntityDimensions size, CallbackInfoReturnable<Float> result) {
        if (!movelikezimo$groundPose(pose)) return;
        if (movelikezimo$state.active) result.setReturnValue(SlideState.EYE_HEIGHT);
        else if (movelikezimo$state.prone.active()) result.setReturnValue(movelikezimo$state.prone.eyeHeight());
    }

    @Inject(method = {"updatePlayerPose()V", "m_7594_()V"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void movelikezimo$keepGroundPose(CallbackInfo result) {
        Player player = (Player) (Object) this;
        if (movelikezimo$groundPose(player.getPose()) && movelikezimo$state.prone.active()
                && player.isAlive() && !player.isSpectator() && !player.isInWater() && !player.isInLava()) {
            player.setPose(Pose.STANDING);
            result.cancel();
        }
    }

    @Unique private boolean movelikezimo$groundPose(Pose pose) {
        return movelikezimo$state != null && (pose == Pose.STANDING || pose == Pose.CROUCHING);
    }
}
