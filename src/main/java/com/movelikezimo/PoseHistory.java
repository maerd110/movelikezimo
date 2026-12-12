package com.movelikezimo;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/** Server tick snapshots. All ages are in ticks before the newest sample. */
public final class PoseHistory {
    private static final int CAPACITY = 40;
    private final Sample[] samples = new Sample[CAPACITY];
    private int newest;
    private int size;

    // A null pose marks e.g. a passenger: keep time, but let TaCZ handle that pose.
    private record Sample(Vec3 feet, BodyPose.Frame pose) {}

    public record Window(double age, double older, boolean live) {
        public static Window of(int pingMs, double maxSaveMs, double offset) {
            int last = (int) Math.min(CAPACITY, Math.max(2, Math.round(maxSaveMs / 50.0))) - 1;
            double age = Mth.clamp(pingMs / 50.0, 0, last);
            // TaCZ moves the box by (offset - 5) * velocity, then covers one tick of travel.
            // Sample the actual path instead of extending the old velocity through a stop or turn.
            // Clamp the whole interval so it still covers one tick at the history limit.
            return new Window(age, Mth.clamp(age + 5 - offset, 0, last), false);
        }

        public static Window current(double offset) {
            // With latency correction disabled TaCZ uses the current tick's velocity only.
            return new Window(0, Mth.clamp(5 - offset, 0, 4), true);
        }

        public double searchPadding() {
            // This only selects candidates. A part must still intersect the block-clipped ray.
            return Math.max(older, 1) * SlideState.MAX_SLIDE_SPEED;
        }
    }

    public record Motion(BodyPose.Frame pose, Vec3 first, Vec3 pivot, Vec3 last) {
        static Motion current(BodyPose.Frame pose, Vec3 previous, Window window) {
            Vec3 feet = pose.feet();
            if (feet.distanceToSqr(previous) > 4) previous = feet;
            Vec3 from = feet.lerp(previous, window.older);
            Vec3 to = feet.lerp(previous, window.older - 1);
            return new Motion(pose, from, to, to);
        }

        public SlidePose.Hit clip(Vec3 start, Vec3 end) {
            // Reject distant candidates before rotating the ray for every limb. The
            // envelope covers all parts, including an extended prone hand or raised arm.
            var bounds = new AABB(first, last).minmax(new AABB(pivot, pivot)).inflate(2.5);
            if (!bounds.contains(start) && bounds.clip(start, end).isEmpty()) return null;
            var hit = SlidePose.sweep(start, end, first, pivot, pose.yaw(), pose.parts());
            if (pivot.equals(last)) return hit;
            var next = SlidePose.sweep(start, end, pivot, last, pose.yaw(), pose.parts());
            if (next == null) return hit;
            return hit == null || start.distanceToSqr(next.position()) < start.distanceToSqr(hit.position())
                    ? next : hit;
        }
    }

    void add(Vec3 feet, BodyPose.Frame pose) {
        if (discontinuous(feet)) clear();
        newest = (newest + 1) % CAPACITY;
        samples[newest] = new Sample(feet, pose);
        size = Math.min(size + 1, CAPACITY);
    }

    boolean discontinuous(Vec3 feet) {
        return size > 0 && samples[newest].feet.distanceToSqr(feet) > 4;
    }

    boolean isEmpty() { return size == 0; }

    void clear() {
        Arrays.fill(samples, null);
        newest = size = 0;
    }

    private Sample at(int age) {
        return samples[(newest + CAPACITY - Math.min(age, size - 1)) % CAPACITY];
    }

    private Vec3 position(double age) {
        // A forward offset may request a future sample. Limit prediction to one tick.
        if (age < 0) return at(0).feet.lerp(at(1).feet, age);
        int tick = (int) age;
        Vec3 feet = at(tick).feet;
        return age == tick ? feet : feet.lerp(at(tick + 1).feet, age - tick);
    }

    Motion lookup(Window window) {
        if (size == 0) return null;
        // Select a single anatomical pose at the ping-corrected time. Never blend a
        // standing hitbox into a prone one. Motion compensation only moves its origin.
        var pose = at((int) Math.round(window.age)).pose;
        if (pose == null) return null;
        double older = Math.min(window.older, size - 1);
        double newer = older - 1;
        Vec3 first = position(older);
        Vec3 last = position(newer);
        // A fractional interval may span a change of direction at the intervening tick.
        int middle = (int) Math.floor(older);
        Vec3 pivot = newer < middle && middle < older ? position(middle) : last;
        return new Motion(pose, first, pivot, last);
    }
}
