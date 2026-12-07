package com.movelikezimo;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

public final class ProneState {
    // Advance at 15/156 and 10/156 of the animation per tick (10.4 and 15.6 ticks).
    private static final int FULL = 156;
    private static final int LOWER_STEP = 15;
    private static final int RISE_STEP = 10;
    private static final EntityDimensions STANDING = EntityDimensions.scalable(.6f, 1.8f);
    private static final EntityDimensions CROUCHING = EntityDimensions.scalable(.6f, 1.5f);

    private boolean down;
    private int steps;
    private int previous;
    private boolean crouchedStart;

    public boolean active() { return down || steps > 0; }
    boolean down() { return down; }
    int steps() { return steps; }
    boolean crouchedStart() { return crouchedStart; }

    public float progress(float partial) {
        float t = Mth.lerp(partial, previous, steps) / FULL;
        return t * t * (3 - 2 * t);
    }

    public EntityDimensions dimensions() {
        return EntityDimensions.scalable(.6f, Mth.lerp(progress(1), uprightSize().height, .82f));
    }

    public float eyeHeight() {
        return Mth.lerp(progress(1), crouchedStart ? 1.27f : 1.62f, .49f);
    }

    boolean request(Player player, boolean down, boolean crouch) {
        if (down && this.down) return true;
        if (!down && !fitsUpright(player, crouch)) return false;
        if (down && steps == 0) crouchedStart = player.getPose() == Pose.CROUCHING;
        if (!down) crouchedStart = crouch;
        this.down = down;
        if (down) {
            player.setSprinting(false);
            TaczSlide.clearSprint(player);
        }
        return true;
    }

    void sync(Player player, boolean down, int steps, boolean crouchedStart) {
        this.down = down;
        this.crouchedStart = crouchedStart;
        if (this.steps != steps) {
            this.previous = this.steps = Mth.clamp(steps, 0, FULL);
            if (steps == 0) player.setPose(crouchedStart ? Pose.CROUCHING : Pose.STANDING);
            player.refreshDimensions();
        }
    }

    boolean tick(Player player) {
        previous = steps;
        boolean blocked = !down && steps > 0 && !fitsUpright(player, crouchedStart);
        if (blocked) down = true;
        steps = Mth.clamp(steps + (down ? LOWER_STEP : -RISE_STEP), 0, FULL);
        if (steps != previous) {
            if (steps == 0) player.setPose(crouchedStart ? Pose.CROUCHING : Pose.STANDING);
            player.refreshDimensions();
        }
        return blocked;
    }

    void clear(Player player) {
        if (active()) sync(player, false, 0, crouchedStart);
    }

    private boolean fitsUpright(Player player, boolean crouch) {
        return player.level().noCollision(player, (crouch ? CROUCHING : STANDING).makeBoundingBox(player.position()).deflate(1.0E-5));
    }

    private EntityDimensions uprightSize() { return crouchedStart ? CROUCHING : STANDING; }
}
