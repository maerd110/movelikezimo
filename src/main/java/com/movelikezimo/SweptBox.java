package com.movelikezimo;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Clips a finite line segment against a box translated along a second segment. */
final class SweptBox {
    private double enter;
    private double exit = 1;

    static double entry(AABB box, Vec3 from, Vec3 to, Vec3 move) {
        // Center the swept volume at the midpoint of the motion. Its face normals
        // are the three box axes and their cross products with the travel vector.
        // Using only the first three would also hit empty corners on diagonal moves.
        Vec3 p = from.subtract(box.getCenter()).subtract(move.scale(.5));
        Vec3 v = to.subtract(from);
        double x = box.getXsize() * .5, y = box.getYsize() * .5, z = box.getZsize() * .5;
        double dx = move.x, dy = move.y, dz = move.z;
        SweptBox interval = new SweptBox();
        if (!interval.slab(p.x, v.x, x + Math.abs(dx) * .5)
                || !interval.slab(p.y, v.y, y + Math.abs(dy) * .5)
                || !interval.slab(p.z, v.z, z + Math.abs(dz) * .5)) return Double.POSITIVE_INFINITY;
        if (move.lengthSqr() > 1e-16
                && (!interval.slab(p.x * dy - p.y * dx, v.x * dy - v.y * dx, x * Math.abs(dy) + y * Math.abs(dx))
                || !interval.slab(p.x * dz - p.z * dx, v.x * dz - v.z * dx, x * Math.abs(dz) + z * Math.abs(dx))
                || !interval.slab(p.y * dz - p.z * dy, v.y * dz - v.z * dy, y * Math.abs(dz) + z * Math.abs(dy)))) {
            return Double.POSITIVE_INFINITY;
        }
        return interval.enter;
    }

    private boolean slab(double origin, double direction, double extent) {
        if (Math.abs(direction) < 1e-12) return Math.abs(origin) <= extent + 1e-10;
        double a = (-extent - origin) / direction;
        double b = (extent - origin) / direction;
        enter = Math.max(enter, Math.min(a, b));
        exit = Math.min(exit, Math.max(a, b));
        return enter <= exit;
    }
}
