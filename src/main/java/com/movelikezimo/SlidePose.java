package com.movelikezimo;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class SlidePose {
    private static final double MODEL_SCALE = .9375 / 16;
    private static final double MODEL_FLOOR = 1.501 * 16;
    // PlayerRenderer.getRenderOffset lowers a crouching model before it is scaled.
    static final double CROUCH_MODEL_Y = .125 / MODEL_SCALE;
    private static final float LEAN = -1.056f;
    private static final float TWIST = -.16f;
    private static final float LEAN_LEFT = .20f;
    private static final Vec3 HIP_OFFSET = new Vec3(0, 12, 0).xRot(-LEAN).yRot(TWIST).zRot(-LEAN_LEFT);
    private static final Vec3 TORSO = new Vec3(-HIP_OFFSET.x, 10 + (1.10 - SlideState.EYE_HEIGHT) / MODEL_SCALE,
            5.47 - 12 * Math.sin(-LEAN) - HIP_OFFSET.z);
    private static final Vec3 HIPS = TORSO.add(HIP_OFFSET);
    private static final AABB LIMB_HALF = new AABB(-2, 0, -2, 2, 6, 2);

    private SlidePose() {}

    static double modelFloor() { return MODEL_FLOOR; }

    public record Part(Vec3 pivot, float pitch, float yaw, float roll, AABB bounds, boolean head) {
        Vec3 toPart(Vec3 point) { return rotateToPart(point.subtract(pivot)); }
        private Vec3 rotateToPart(Vec3 delta) { return delta.zRot(roll).yRot(-yaw).xRot(pitch); }
        public Vec3 toModel(Vec3 point) { return point.xRot(-pitch).yRot(yaw).zRot(-roll).add(pivot); }
    }

    public static Part head(float pitch) {
        return new Part(TORSO, pitch * Mth.DEG_TO_RAD, 0, 0,
                new AABB(-4, -8, -4, 4, 0, 4), true);
    }

    public static final Part BODY = new Part(TORSO, LEAN, TWIST, LEAN_LEFT, new AABB(-4, 0, -2, 4, 12, 2), false);
    public static final Part RIGHT_THIGH = new Part(HIPS.add(-1.9, 0, 0), -1.72f, .07f, 0, LIMB_HALF, false);
    public static final Part RIGHT_SHIN = plantedShin(RIGHT_THIGH, .07f);
    public static final Part LEFT_THIGH = new Part(HIPS.add(1.9, 0, 0), -1.37f, -.70f, 0, LIMB_HALF, false);
    public static final Part LEFT_SHIN = plantedShin(LEFT_THIGH, 2.25f);
    public static final Vec3 RIGHT_SHOULDER = BODY.toModel(new Vec3(-5, 2, 0));
    public static final Part LEFT_ARM = supportArm(false);
    private static final Part SLIM_LEFT_ARM = supportArm(true);

    private static Part supportArm(boolean slim) {
        return atFloor(new Part(BODY.toModel(new Vec3(5, 2, 0)), .25f, TWIST, -.81f,
                BodyPose.arm(true, slim), false));
    }

    public static Part leftArm(boolean slim) {
        return slim ? SLIM_LEFT_ARM : LEFT_ARM;
    }

    private static Part plantedShin(Part thigh, float yaw) {
        var knee = thigh.toModel(new Vec3(0, LIMB_HALF.maxY, 0));
        double length = LIMB_HALF.maxY;
        double depth = LIMB_HALF.maxZ;
        // Solve length * cos(angle) + depth * sin(angle) so the outer foot corner meets the floor.
        double angle = Math.atan2(depth, length)
                + Math.acos(Mth.clamp((MODEL_FLOOR - knee.y) / Math.hypot(length, depth), -1, 1));
        return new Part(knee, (float) -angle, yaw, 0, LIMB_HALF, false);
    }

    private static Part atFloor(Part part) {
        var box = part.bounds;
        double lowest = Double.NEGATIVE_INFINITY;
        for (double x : new double[]{box.minX, box.maxX}) {
            for (double y : new double[]{box.minY, box.maxY}) {
                for (double z : new double[]{box.minZ, box.maxZ}) {
                    lowest = Math.max(lowest, part.toModel(new Vec3(x, y, z)).y);
                }
            }
        }
        return new Part(part.pivot.add(0, MODEL_FLOOR - lowest, 0), part.pitch, part.yaw, part.roll, box, part.head);
    }

    public static List<Part> parts(float pitch) {
        return parts(pitch, 0, 0, 0, false);
    }

    static List<Part> parts(float pitch, float rightPitch, float rightYaw, float rightRoll, boolean slim) {
        var rightArm = new Part(RIGHT_SHOULDER, rightPitch, rightYaw, rightRoll, BodyPose.arm(false, slim), false);
        return List.of(head(pitch), BODY, RIGHT_THIGH, RIGHT_SHIN, LEFT_THIGH, LEFT_SHIN, leftArm(slim), rightArm);
    }

    public static Vec3 toWorld(Vec3 model, Vec3 feet, float yaw) {
        return new Vec3(model.x, MODEL_FLOOR - model.y, -model.z).scale(MODEL_SCALE)
                .yRot(-yaw * Mth.DEG_TO_RAD).add(feet);
    }

    private static Vec3 toModel(Vec3 world, Vec3 feet, float yaw) {
        Vec3 local = world.subtract(feet).yRot(yaw * Mth.DEG_TO_RAD).scale(1 / MODEL_SCALE);
        return new Vec3(local.x, MODEL_FLOOR - local.y, -local.z);
    }

    public record Hit(Vec3 position, boolean headshot) {}

    public static Hit clip(Vec3 from, Vec3 to, Vec3 feet, float yaw, float pitch) {
        return clip(from, to, feet, yaw, parts(pitch));
    }

    static Hit clip(Vec3 from, Vec3 to, Vec3 feet, float yaw, List<Part> parts) {
        return sweep(from, to, feet, feet, yaw, parts);
    }

    static Hit sweep(Vec3 from, Vec3 to, Vec3 feet, Vec3 nextFeet, float yaw, List<Part> parts) {
        Vec3 start = toModel(from, feet, yaw);
        Vec3 end = toModel(to, feet, yaw);
        Vec3 travel = feet.equals(nextFeet) ? Vec3.ZERO : toModel(nextFeet, feet, yaw).subtract(0, MODEL_FLOOR, 0);
        double nearest = Double.POSITIVE_INFINITY;
        boolean headshot = false;
        for (var part : parts) {
            Vec3 delta = travel == Vec3.ZERO ? Vec3.ZERO : part.rotateToPart(travel);
            double t = SweptBox.entry(part.bounds, part.toPart(start), part.toPart(end), delta);
            if (t < nearest) {
                nearest = t;
                headshot = part.head;
            }
        }
        return nearest <= 1 ? new Hit(from.lerp(to, nearest), headshot) : null;
    }
}
