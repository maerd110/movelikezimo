package com.movelikezimo.mixin;

import com.movelikezimo.SlideState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "eu.ha3.presencefootsteps.sound.player.ImmediateSoundPlayer", remap = false)
abstract class PresenceFootstepsMixin {
    @Inject(method = "playAttenuatedSound(Lnet/minecraft/world/entity/LivingEntity;Ljava/lang/String;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void movelikezimo$muteProneFootsteps(LivingEntity source, String sound, float volume, float pitch,
                                                CallbackInfo callback) {
        if (SlideState.mutesFootsteps(source)) callback.cancel();
    }
}
