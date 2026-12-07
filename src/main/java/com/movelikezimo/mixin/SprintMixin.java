package com.movelikezimo.mixin;

import com.movelikezimo.SlideState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class SprintMixin {
    @Inject(method = {"setSprinting(Z)V", "m_6858_(Z)V"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void movelikezimo$blockProneSprint(boolean sprinting, CallbackInfo result) {
        if (sprinting && (Object) this instanceof Player player && SlideState.get(player).prone.active()) {
            result.cancel();
        }
    }
}
