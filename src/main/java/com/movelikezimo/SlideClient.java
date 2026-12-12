package com.movelikezimo;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.client.gameplay.LocalPlayerSprint;
import com.tacz.guns.client.input.ShootKey;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = MovelikeZimo.ID, value = Dist.CLIENT)
public final class SlideClient {
    private static final KeyMapping SLIDE = new KeyMapping("key.movelikezimo.slide", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.movelikezimo");
    private static final KeyMapping PRONE = new KeyMapping("key.movelikezimo.prone", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_CONTROL, "key.categories.movelikezimo");

    private SlideClient() {}

    public static boolean isMovementKey(int key, int scanCode) {
        var client = Minecraft.getInstance();
        return client.player != null && client.getCameraEntity() == client.player
                && ((!SLIDE.isUnbound() && SLIDE.isActiveAndMatches(InputConstants.getKey(key, scanCode)))
                || (!PRONE.isUnbound() && PRONE.isActiveAndMatches(InputConstants.getKey(key, scanCode))));
    }

    public static boolean blocksNativeCrawl() {
        var player = Minecraft.getInstance().player;
        return player != null && SlideState.get(player).prone.active();
    }

    static void receive(SlideNetwork.Status status) {
        var client = Minecraft.getInstance();
        if (client.level == null || !(client.level.getEntity(status.entity()) instanceof Player player)) return;
        var state = SlideState.get(player);
        boolean ownPlayer = player == client.player;
        if (ownPlayer && status.sequence() != state.sequence) return;
        if (!status.active()) {
            if (player instanceof LocalPlayer local && state.active) finish(local, state, local.input, false);
            else state.finish(player);
        } else {
            state.setActive(player, true);
            if (!ownPlayer && status.started()) SlidePlayback.play(player, false);
        }
        if (ownPlayer && status.prone()) state.crouchLatched = false;
        if (!ownPlayer || status.prone() != state.prone.down() || status.crouchedStart() != state.prone.crouchedStart()
                || status.proneSteps() == 0 && !status.prone()) {
            state.prone.sync(player, status.prone(), status.proneSteps(), status.crouchedStart());
        }
    }

    @SubscribeEvent
    public static void animateProne(TickEvent.ClientTickEvent event) {
        var client = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || client.level == null || client.isPaused()) return;
        for (Player player : client.level.players()) {
            var prone = SlideState.get(player).prone;
            if (prone.active()) prone.tick(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void input(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        var client = Minecraft.getInstance();
        var state = SlideState.get(player);
        var input = event.getInput();
        boolean pressed = false;
        while (SLIDE.consumeClick()) pressed = true;
        if (!SLIDE.isDown()) state.slideKeyLatch = false;
        if (pressed) {
            pressed = !state.slideKeyLatch;
            state.slideKeyLatch = SLIDE.isDown();
        }
        boolean jump = input.jumping;
        if (!jump) state.jumpLatch = false;
        if (state.jumpLatch) input.jumping = false;

        boolean control = client.screen == null && client.getCameraEntity() == player && SlideServer.canMove(player);
        boolean pronePressed = false;
        while (PRONE.consumeClick()) pronePressed = true;
        boolean proneEdge = pronePressed && !state.proneKeyLatch;
        state.proneKeyLatch = PRONE.isDown() && (state.proneKeyLatch || pronePressed);
        boolean sneakDown = client.options.keyShift.isDown();
        boolean crouchPressed = sneakDown && !state.sneakKeyDown;
        state.sneakKeyDown = sneakDown;
        while (client.options.keyShift.consumeClick()) crouchPressed = true;
        if (control && player.onGround() && proneEdge) {
            if (state.prone.active()) {
                if (state.prone.down()) changeProne(player, state, false, false);
            } else if (!state.active) {
                changeProne(player, state, true, false);
            }
        }
        if (state.prone.active()) {
            if (control && jump && !state.jumpLatch) {
                state.jumpLatch = true;
                if (state.prone.down()) changeProne(player, state, false, false);
            } else if (control && crouchPressed && state.prone.down()) {
                changeProne(player, state, false, true);
            }
            input.jumping = false;
            input.shiftKeyDown = false;
            applyCrawlInput(player, input);
            player.setSprinting(false);
            return;
        }
        if (crouchPressed || input.jumping || !control) state.crouchLatched = false;
        if (state.crouchLatched) {
            input.shiftKeyDown = true;
            applyCrawlInput(player, input);
        }
        if (state.active) {
            if (jump) {
                state.jumpLatch = true;
                input.jumping = false;
            }
            if (pressed || jump || state.remaining <= 0 || !control || !player.onGround()
                    || state.previousPosition.distanceToSqr(player.position()) > 9
                    || (player.horizontalCollision && player.position().subtract(state.previousPosition).horizontalDistanceSqr() < .0064)) {
                finish(player, state, input, control);
                SlideNetwork.request(++state.sequence, false);
                return;
            }
        } else {
            if (!pressed || jump || !control || !player.onGround() || player.tickCount < state.cooldownUntil
                    || !SlideServer.sprinting(player)) return;
            state.remaining = SlideState.TICKS;
            state.direction = desiredDirection(player, input);
            state.setActive(player, true);
            SlidePlayback.play(player, true);
            SlideNetwork.request(++state.sequence, true);
        }

        state.previousPosition = player.position();
        double speed = Mth.lerp((state.remaining-- - 1) / (double) (SlideState.TICKS - 1), .28, SlideState.MAX_SLIDE_SPEED);
        player.setSprinting(false);
        player.setDeltaMovement(state.direction.x * speed, player.getDeltaMovement().y, state.direction.z * speed);
        // Vanilla still handles gravity, steps, the floor and collision. Only replace horizontal input acceleration.
        input.leftImpulse = 0;
        input.forwardImpulse = 0;
    }

    private static void changeProne(LocalPlayer player, SlideState state, boolean down, boolean crouch) {
        if (!state.prone.request(player, down, crouch)) return;
        state.crouchLatched = !down && crouch;
        SlideNetwork.requestProne(++state.sequence, down, crouch);
    }

    private static void applyCrawlInput(LocalPlayer player, Input input) {
        float speed = Mth.clamp(.3f + EnchantmentHelper.getSneakingSpeedBonus(player), 0, 1);
        input.forwardImpulse = ((input.up ? 1 : 0) - (input.down ? 1 : 0)) * speed;
        input.leftImpulse = ((input.left ? 1 : 0) - (input.right ? 1 : 0)) * speed;
    }

    private static Vec3 desiredDirection(LocalPlayer player, Input input) {
        Vec3 desired = new Vec3(input.leftImpulse, 0, input.forwardImpulse);
        if (desired.horizontalDistanceSqr() < .01) desired = new Vec3(0, 0, 1);
        return desired.yRot(-player.getYRot() * Mth.DEG_TO_RAD).normalize();
    }

    private static void finish(LocalPlayer player, SlideState state, Input input, boolean canResume) {
        state.finish(player);
        Vec3 motion = player.getDeltaMovement();
        if (motion.horizontalDistanceSqr() > .13 * .13) {
            Vec3 clipped = new Vec3(motion.x, 0, motion.z).normalize().scale(.13);
            player.setDeltaMovement(clipped.x, motion.y, clipped.z);
        }
        if (canResume && player.onGround() && input.forwardImpulse > .8f && !input.shiftKeyDown
                && !player.isUsingItem() && (player.getFoodData().getFoodLevel() > 6 || player.getAbilities().mayfly)
                && (!TaczSlide.holdingGun(player) || TaczInput.canResumeSprint(player))) player.setSprinting(true);
    }

    // This call site is outside vanilla aiStep, so TaCZ's sprint hook does not cover it.
    private static final class TaczInput {
        static boolean canResumeSprint(LocalPlayer player) {
            return !LocalPlayerSprint.stopSprint && !ShootKey.SHOOT_KEY.isDown()
                    && !IClientPlayerGunOperator.fromLocalPlayer(player).isAim()
                    && IGunOperator.fromLivingEntity(player).getProcessedSprintStatus(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void alignModelOrigin(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        var state = SlideState.get(player);
        if (!state.active && !state.prone.active()) return;
        var offset = event.getRenderer().getRenderOffset(player, event.getPartialTick());
        event.getPoseStack().translate(-offset.x, -offset.y, -offset.z);
    }

    @Mod.EventBusSubscriber(modid = MovelikeZimo.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(SLIDE);
            event.register(PRONE);
        }
    }
}
