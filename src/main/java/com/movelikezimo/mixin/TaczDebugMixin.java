package com.movelikezimo.mixin;

import com.movelikezimo.BodyPose;
import com.movelikezimo.SlideState;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.RenderLivingEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.tacz.guns.client.event.RenderHeadShotAABB", remap = false)
abstract class TaczDebugMixin {
    @Inject(method = "onRenderEntity(Lnet/minecraftforge/client/event/RenderLivingEvent$Post;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void movelikezimo$hideStandingBox(RenderLivingEvent.Post<?, ?> event, CallbackInfo result) {
        if (event.getEntity() instanceof Player player && (BodyPose.usesUpright(player)
                || SlideState.get(player).active || SlideState.get(player).prone.active())) result.cancel();
    }
}
