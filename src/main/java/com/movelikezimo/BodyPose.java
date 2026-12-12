package com.movelikezimo;

import com.google.gson.Gson;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

public final class BodyPose {
    public static final AABB HEAD = new AABB(-4, -8, -4, 4, 0, 4);
    public static final AABB BODY = new AABB(-4, 0, -2, 4, 12, 2);
    public static final AABB LEG = new AABB(-2, 0, -2, 2, 12, 2);
    private static final Gson JSON = new Gson();
    private static final float HALF_PI = Mth.HALF_PI;

    private BodyPose() {}

    public record Frame(Vec3 feet, float yaw, List<SlidePose.Part> parts) {
        public SlidePose.Hit clip(Vec3 start, Vec3 end) {
            return SlidePose.clip(start, end, feet, yaw, parts);
        }
    }

    public static boolean usesUpright(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isPassenger()
                && !player.isAutoSpinAttack() && !player.isFallFlying()
                && (player.getPose() == Pose.STANDING || player.getPose() == Pose.CROUCHING);
    }

    public static Frame sample(Player player, float partial) {
        SlideState state = SlideState.get(player);
        Vec3 feet = player.getPosition(partial);
        float look = groundYaw(player, partial);
        float pitch = Mth.lerp(partial, player.xRotO, player.getXRot());
        boolean slim = state.slimProfile(player);
        if (state.prone.active()) return new Frame(feet, look, prone(player, partial, pitch, slim));
        if (!state.active && !usesUpright(player)) return null;
        float bodyYaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.wrapDegrees(Mth.rotLerp(partial, player.yHeadRotO, player.yHeadRot) - bodyYaw);
        boolean crouching = player.isCrouching();
        if (state.active) {
            // The slide renderer moves the right shoulder but retains the original arm rotations.
            var arms = arms(player, partial, pitch, headYaw, walkSwing(player, partial), crouching);
            return new Frame(feet, look, SlidePose.parts(pitch, arms.rightPitch, arms.rightYaw, arms.roll, slim));
        }
        // SlideClient.alignModelOrigin cancels the render offset only during a slide or prone transition.
        return new Frame(feet, bodyYaw, upright(player, partial, pitch, headYaw, slim, crouching,
                crouching ? SlidePose.CROUCH_MODEL_Y : 0));
    }

    public static List<SlidePose.Part> prone(Player player, float partial, float pitch, boolean slim) {
        var state = SlideState.get(player).prone;
        float t = state.progress(partial);
        float drop = ease(t / .48f);
        float extend = ease((t - .45f) / .55f);
        float plant = support(t);
        var stride = SlideState.get(player).stride(player);
        float gait = Mth.sin(stride.position(partial) * 1.25f) * stride.speed(partial) * extend;
        List<SlidePose.Part> upright = upright(player, partial, pitch, 0, slim, state.crouchedStart(), 0);
        var initialBody = upright.get(1);
        Vec3 hips = initialBody.toModel(new Vec3(0, 12, 0))
                .lerp(new Vec3(0, 17.5, .75), drop).lerp(new Vec3(0, 19.95, 0), extend);
        float lean = Mth.lerp(extend, Mth.lerp(drop, initialBody.pitch(), .91f), HALF_PI);
        var torso = part(hips.subtract(new Vec3(0, 12, 0).xRot(-lean)), lean, 0, 0, BODY, false);
        Vec3 head = upright.get(0).pivot().lerp(torso.pivot(), drop).add(0, 0, -.2 * extend);
        float look = pitch * Mth.DEG_TO_RAD;
        double shoulderHeight = slim ? 2.5 : 2;
        Vec3 rightShoulder = upright.get(2).pivot()
                .lerp(torso.toModel(new Vec3(-4.95, shoulderHeight, 0)), drop);
        Vec3 leftShoulder = upright.get(3).pivot()
                .lerp(torso.toModel(new Vec3(4.95, shoulderHeight, 0)), drop);
        rightShoulder = rightShoulder.add(0, .12 * extend, -.8 * extend + gait);
        leftShoulder = leftShoulder.add(.35 * plant, .28 * extend, -1.6 * extend * (1 - plant) - gait);

        float rightPitch = Mth.lerp(t, upright.get(2).pitch(), -HALF_PI - .12f + gait * .12f);
        float leftGrip = Mth.lerp(t, upright.get(3).pitch(), -HALF_PI - .15f - gait * .12f);
        // Find a forward reach that puts the glove's bottom edge on the floor during support.
        double reach = SlidePose.modelFloor() - leftShoulder.y;
        float contact = (float) (Math.atan2(2, 10) - Math.acos(Mth.clamp(reach / Math.hypot(10, 2), -1, 1)));
        float leftPitch = Mth.lerp(plant, leftGrip, contact);

        var parts = new java.util.ArrayList<SlidePose.Part>(8);
        parts.add(part(head, Mth.lerp(extend, look, .24f + look * .58f), 0, 0, HEAD, true));
        parts.add(torso);
        parts.add(part(rightShoulder, rightPitch, Mth.lerp(t, upright.get(2).yaw(), -.18f), 0,
                arm(false, slim), false));
        parts.add(part(leftShoulder, leftPitch, Mth.lerp(t, upright.get(3).yaw(), .21f) * (1 - plant),
                -.07f * plant, arm(true, slim), false));
        addLeg(parts, upright.get(4), hips.add(-1.9, .05, 0), -.21f, gait, drop, extend);
        addLeg(parts, upright.get(5), hips.add(1.9, .05, 0), .25f, -gait, drop, extend);
        return keepAboveFloor(parts, t);
    }

    private static final AABB LEG_SEGMENT = new AABB(-2, 0, -2, 2, 6, 2);

    private static void addLeg(List<SlidePose.Part> parts, SlidePose.Part upright, Vec3 hip, float outward,
                               float gait, float drop, float extend) {
        float thighAngle = Mth.lerp(extend, Mth.lerp(drop, upright.pitch(), -.73f), HALF_PI - .04f + gait * .10f);
        float shinAngle = Mth.lerp(extend, Mth.lerp(drop, upright.pitch(), 1.26f), HALF_PI - .04f + gait * .10f);
        float spread = outward * Mth.lerp(extend, drop * .45f, 1);
        var thigh = part(upright.pivot().lerp(hip, drop), thighAngle, spread, 0, LEG_SEGMENT, false);
        parts.add(thigh);
        parts.add(part(thigh.toModel(new Vec3(0, 6, 0)), shinAngle, spread, 0, LEG_SEGMENT, false));
    }

    public static float support(float progress) {
        return ease((progress - .10f) / .34f) * (1 - ease((progress - .55f) / .39f));
    }

    private static float ease(float input) {
        float t = Mth.clamp(input, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static float groundYaw(Player player, float partial) {
        return Mth.rotLerp(partial, player.yRotO, player.getYRot());
    }

    private static List<SlidePose.Part> keepAboveFloor(List<SlidePose.Part> parts, float progress) {
        if (progress == 0) return parts;
        double clearance = SlidePose.modelFloor();
        double lift = 0;
        for (var part : parts) {
            lift = Math.max(lift, maxY(part) - clearance);
        }
        if (lift <= 0) return parts;
        Vec3 liftOffset = new Vec3(0, -lift, 0);
        return parts.stream().map(p -> part(p.pivot().add(liftOffset), p.pitch(), p.yaw(), p.roll(), p.bounds(), p.head())).toList();
    }

    private static double maxY(SlidePose.Part part) {
        Vec3 center = part.bounds().getCenter();
        double x = Math.abs(part.toModel(new Vec3(1, 0, 0)).y - part.pivot().y);
        double y = Math.abs(part.toModel(new Vec3(0, 1, 0)).y - part.pivot().y);
        double z = Math.abs(part.toModel(new Vec3(0, 0, 1)).y - part.pivot().y);
        return part.toModel(center).y + (part.bounds().getXsize() * x
                + part.bounds().getYsize() * y + part.bounds().getZsize() * z) * .5;
    }

    private static float walkSwing(Player player, float partial) {
        var stride = SlideState.get(player).stride(player);
        return Mth.cos(stride.position(partial) * .6662f) * Math.min(1, stride.speed(partial));
    }

    private record Arms(float rightPitch, float rightYaw, float leftPitch, float leftYaw, float roll) {}

    private static Arms arms(Player player, float partial, float pitch, float headYaw, float swing, boolean crouching) {
        float age = player.tickCount + partial;
        float roll = Mth.cos(age * .09f) * .05f + .05f;
        if (TaczSlide.holdingGun(player)) {
            // TaCZ's default third-person animation replaces vanilla arm pitch and yaw after crouching.
            float progress = Mth.clamp(TaczSlide.aimingProgress(player), 0, 1);
            float armPitch = pitch * Mth.DEG_TO_RAD - Mth.lerp(progress, 1.4f, 1.6f);
            float yaw = headYaw * Mth.DEG_TO_RAD;
            return new Arms(armPitch, yaw - Mth.lerp(progress, .3f, .35f), armPitch, yaw + .8f, roll);
        }
        float bend = crouching ? .4f : 0;
        float bob = Mth.sin(age * .067f) * .05f;
        return new Arms(bend - swing + bob, 0, bend + swing - bob, 0, roll);
    }

    private static List<SlidePose.Part> upright(Player player, float partial, float pitch, float headYaw,
                                                boolean slim, boolean crouching, double offsetY) {
        float swing = walkSwing(player, partial);
        float leg = swing * 1.4f;
        var arms = arms(player, partial, pitch, headYaw, swing, crouching);
        double y = offsetY + (crouching ? 3.2 : 0);
        double z = crouching ? 4 : 0;
        double hipY = offsetY + (crouching ? 12.2 : 12);
        return List.of(
                part(new Vec3(0, offsetY + (crouching ? 4.2 : 0), 0), pitch * Mth.DEG_TO_RAD,
                        headYaw * Mth.DEG_TO_RAD, 0, HEAD, true),
                part(new Vec3(0, y, 0), crouching ? .5f : 0, 0, 0, BODY, false),
                part(new Vec3(-5, 2 + y, 0), arms.rightPitch, arms.rightYaw, arms.roll, arm(false, slim), false),
                part(new Vec3(5, 2 + y, 0), arms.leftPitch, arms.leftYaw, -arms.roll, arm(true, slim), false),
                part(new Vec3(-1.9, hipY, z), leg, 0, 0, LEG, false),
                part(new Vec3(1.9, hipY, z), -leg, 0, 0, LEG, false)
        );
    }

    public static AABB arm(boolean left, boolean slim) {
        double outer = slim ? 2 : 3;
        return new AABB(left ? -1 : -outer, -2, -2, left ? outer : 1, 10, 2);
    }

    static boolean slimProfile(Player player) {
        return player.getGameProfile().getProperties().get("textures").stream().findFirst().map(texture -> {
            try {
                String data = new String(Base64.getDecoder().decode(texture.getValue()), StandardCharsets.UTF_8);
                var textures = JSON.fromJson(data, SkinTextures.class).textures();
                var skin = textures == null ? null : textures.get("SKIN");
                return skin != null && skin.metadata() != null && "slim".equals(skin.metadata().get("model"));
            } catch (RuntimeException badProfile) {
                return false;
            }
        }).orElse(false);
    }

    private record SkinTextures(Map<String, Skin> textures) {}
    private record Skin(Map<String, String> metadata) {}

    private static SlidePose.Part part(Vec3 pos, float pitch, float yaw, float roll, AABB box, boolean head) {
        return new SlidePose.Part(pos, pitch, yaw, roll, box, head);
    }

}
