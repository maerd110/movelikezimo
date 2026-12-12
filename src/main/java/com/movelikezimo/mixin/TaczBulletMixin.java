package com.movelikezimo.mixin;

import com.movelikezimo.BodyPose;
import com.movelikezimo.PoseHistory;
import com.movelikezimo.SlidePose;
import com.movelikezimo.SlideState;
import com.tacz.guns.config.common.OtherConfig;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.tacz.guns.util.EntityUtil", remap = false)
abstract class TaczBulletMixin {
    @Unique
    private static PoseHistory.Window movelikezimo$window(ServerPlayer shooter) {
        double offset = OtherConfig.SERVER_HITBOX_OFFSET.get();
        if (!OtherConfig.SERVER_HITBOX_LATENCY_FIX.get()) return PoseHistory.Window.current(offset);
        return PoseHistory.Window.of(shooter.latency, OtherConfig.SERVER_HITBOX_LATENCY_MAX_SAVE_MS.get(), offset);
    }

    // TaCZ queries present-day entity bounds before getHitResult can inspect old poses.
    // Include the prone hand reach and the travel during this shooter's rewind window.
    @ModifyConstant(method = {"findEntityOnPath", "findEntitiesOnPath"},
            constant = @Constant(doubleValue = 1.0, ordinal = 0), require = 0, remap = false)
    private static double movelikezimo$includeProneReach(double padding, Projectile bullet) {
        double travel = bullet.getOwner() instanceof ServerPlayer shooter
                ? movelikezimo$window(shooter).searchPadding() : 0;
        return padding + .5 + travel;
    }

    @Inject(method = "getHitResult(Lnet/minecraft/world/entity/projectile/Projectile;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Lcom/tacz/guns/entity/EntityKineticBullet$EntityResult;",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void movelikezimo$hit(Projectile bullet, Entity entity, Vec3 start, Vec3 end,
                                       CallbackInfoReturnable<EntityKineticBullet.EntityResult> result) {
        if (!(entity instanceof Player target)) return;
        SlidePose.Hit hit;
        if (target instanceof ServerPlayer && bullet.getOwner() instanceof ServerPlayer shooter) {
            var motion = SlideState.get(target).motion(target, movelikezimo$window(shooter));
            if (motion == null) return;
            hit = motion.clip(start, end);
        } else {
            var frame = BodyPose.sample(target, 1);
            if (frame == null) return;
            hit = frame.clip(start, end);
        }
        result.setReturnValue(hit == null ? null : new EntityKineticBullet.EntityResult(target, hit.position(), hit.headshot()));
    }
}
