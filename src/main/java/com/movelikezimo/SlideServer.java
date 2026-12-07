package com.movelikezimo;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MovelikeZimo.ID)
public final class SlideServer {
    private SlideServer() {}

    static boolean canMove(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isSleeping()
                && !player.getAbilities().flying && !player.isFallFlying() && !player.isSwimming()
                && !player.isInWater() && !player.isInLava() && !player.onClimbable()
                && player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 1.0E-5;
    }

    static boolean sprinting(Player player) {
        return player.isSprinting() || TaczSlide.sprinting(player);
    }

    static void request(ServerPlayer player, int sequence, boolean start) {
        var state = SlideState.get(player);
        if (sequence <= state.sequence) return;
        state.sequence = sequence;
        if (start && !state.active && !state.prone.active() && player.tickCount >= state.cooldownUntil && player.onGround()
                && canMove(player) && player.getCamera() == player && sprinting(player)) {
            state.remaining = SlideState.TICKS + 2;
            state.setActive(player, true);
            player.setSprinting(false);
            TaczSlide.clearSprint(player);
            SlideNetwork.publish(player);
            SlideSounds.play(player);
        } else if (!start && state.active) {
            stop(player);
        } else {
            SlideNetwork.reply(player, player);
        }
    }

    static void requestProne(ServerPlayer player, int sequence, boolean down, boolean crouch) {
        var state = SlideState.get(player);
        if (sequence <= state.sequence) return;
        state.sequence = sequence;
        if (down && (!canMove(player) || !player.onGround() || player.getCamera() != player)) {
            SlideNetwork.reply(player, player);
            return;
        }
        if (down && state.active) state.finish(player);
        if (state.prone.request(player, down, crouch)) {
            if (down) {
                player.setSprinting(false);
                TaczSlide.clearSprint(player);
            }
            SlideNetwork.publish(player);
        } else {
            SlideNetwork.reply(player, player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        var state = SlideState.get(player);
        if (state.prone.active()) {
            if (!canMove(player) || player.getCamera() != player) {
                state.prone.clear(player);
                SlideNetwork.publish(player);
            } else {
                boolean blocked = state.prone.tick(player);
                if (blocked || !state.prone.active()) SlideNetwork.publish(player);
                player.setSprinting(false);
                TaczSlide.clearSprint(player);
            }
        }
        state.recordPose(player);
        if (!state.active) return;
        if (--state.remaining <= 0 || !canMove(player) || player.getCamera() != player) {
            stop(player);
        } else {
            TaczSlide.clearSprint(player);
        }
    }

    private static void stop(ServerPlayer player) {
        SlideState.get(player).finish(player);
        SlideNetwork.publish(player);
    }

    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer target
                && (SlideState.get(target).active || SlideState.get(target).prone.active())) {
            SlideNetwork.reply(observer, target);
        }
    }

    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var state = SlideState.get(player);
        state.clearHistory();
        state.prone.clear(player);
        if (state.active) stop(player);
        else SlideNetwork.publish(player);
    }
}
