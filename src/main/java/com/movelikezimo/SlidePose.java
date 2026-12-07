package com.movelikezimo;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class SlidePose {
    private static final double MODEL_SCALE = .9375 / 16;
    private static final double MODEL_FLOOR = 1.501 * 16;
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
        Vec3 toPart(Vec3 point) { return point.subtract(pivot).zRot(roll).yRot(-yaw).xRot(pitch); }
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
    public static final Part LEFT_ARM = atFloor(new Part(BODY.toModel(new Vec3(5, 2, 0)), .25f, TWIST, -.81f,
            new AABB(-1, -2, -2, 3, 10, 2), false));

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
        return List.of(head(pitch), BODY, RIGHT_THIGH, RIGHT_SHIN, LEFT_THIGH, LEFT_SHIN, LEFT_ARM);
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
        Vec3 start = toModel(from, feet, yaw);
        Vec3 end = toModel(to, feet, yaw);
        Hit nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (var part : parts) {
            Vec3 localStart = part.toPart(start);
            Vec3 intersection = part.bounds.contains(localStart) ? localStart
                    : part.bounds.clip(localStart, part.toPart(end)).orElse(null);
            if (intersection == null) continue;
            Vec3 world = toWorld(part.toModel(intersection), feet, yaw);
            double hitDistance = from.distanceToSqr(world);
            if (hitDistance < distance) {
                distance = hitDistance;
                nearest = new Hit(world, part.head);
            }
        }
        return nearest;
    }
}
