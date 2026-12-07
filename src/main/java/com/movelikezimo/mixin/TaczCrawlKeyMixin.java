package com.movelikezimo.mixin;

import com.movelikezimo.SlideClient;
import net.minecraftforge.client.event.InputEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.tacz.guns.client.input.CrawlKey", remap = false)
abstract class TaczCrawlKeyMixin {
    @Inject(method = "onCrawlPress(Lnet/minecraftforge/client/event/InputEvent$Key;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void movelikezimo$keepSharedKeyForSlide(InputEvent.Key event, CallbackInfo result) {
        if (SlideClient.blocksNativeCrawl() || SlideClient.isMovementKey(event.getKey(), event.getScanCode())) result.cancel();
    }

    @Inject(method = "onCrawlControllerPress(Z)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private static void movelikezimo$keepControllerCrawlSeparate(boolean down, CallbackInfoReturnable<Boolean> result) {
        if (SlideClient.blocksNativeCrawl()) result.setReturnValue(false);
    }
}
