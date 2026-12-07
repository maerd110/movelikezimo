package com.movelikezimo.mixin;

import com.movelikezimo.BodyPose;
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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.tacz.guns.util.EntityUtil", remap = false)
abstract class TaczBulletMixin {
    // A prone hand can reach beyond TaCZ's default one-block padding from the player hull.
    @ModifyConstant(method = {"findEntityOnPath", "findEntitiesOnPath"},
            constant = @Constant(doubleValue = 1.0, ordinal = 0), require = 0, remap = false)
    private static double movelikezimo$includeProneReach(double padding) {
        return padding + .5;
    }

    @Inject(method = "getHitResult(Lnet/minecraft/world/entity/projectile/Projectile;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Lcom/tacz/guns/entity/EntityKineticBullet$EntityResult;",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void movelikezimo$hit(Projectile bullet, Entity entity, Vec3 start, Vec3 end,
                                       CallbackInfoReturnable<EntityKineticBullet.EntityResult> result) {
        if (!(entity instanceof Player target)) return;
        var state = SlideState.get(target);
        BodyPose.Frame frame;
        if (target instanceof ServerPlayer && bullet.getOwner() instanceof ServerPlayer shooter
                && OtherConfig.SERVER_HITBOX_LATENCY_FIX.get() && state.hasPoseHistory()) {
            int rewind = Math.max(0, (int) Math.round(shooter.latency / 50.0));
            frame = rewind == 0 ? BodyPose.sample(target, 1) : state.rewoundPose(rewind);
        } else {
            frame = BodyPose.sample(target, 1);
        }
        if (frame == null) return;
        var hit = frame.clip(start, end);
        result.setReturnValue(hit == null ? null : new EntityKineticBullet.EntityResult(target, hit.position(), hit.headshot()));
    }
}
