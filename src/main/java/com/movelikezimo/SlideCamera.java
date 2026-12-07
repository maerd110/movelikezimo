package com.movelikezimo;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MovelikeZimo.ID, value = Dist.CLIENT)
public final class SlideCamera {
    private static final float ROLL_DEGREES = 4.0f;
    private static final float RADIANS_PER_TICK = 1.35f;

    private SlideCamera() {}

    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles event) {
        var player = Minecraft.getInstance().player;
        if (player == null || event.getCamera().getEntity() != player || event.getCamera().isDetached()) return;

        var slide = SlideState.get(player);
        if (!slide.active) return;

        // Movement consumes the first tick before rendering the start of the slide.
        float elapsed = SlideState.TICKS - 1 - slide.remaining + (float) event.getPartialTick();
        float strength = Mth.clamp(1.0f - elapsed / SlideState.TICKS, 0.0f, 1.0f);
        float roll = ROLL_DEGREES * strength * Mth.sin(elapsed * RADIANS_PER_TICK);
        event.setRoll(event.getRoll() + roll);
    }
}
