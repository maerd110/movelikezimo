package com.movelikezimo;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.WalkAnimationState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class SlideState {
    public interface Holder {
        SlideState movelikezimo$slideState();
    }

    static final int TICKS = 12;
    static final double MAX_SLIDE_SPEED = .64;
    static final int COOLDOWN = 8;
    public static final EntityDimensions SIZE = EntityDimensions.scalable(.60f, 1.10f);
    public static final float EYE_HEIGHT = .825f;

    public boolean active;
    public final ProneState prone = new ProneState();
    private final PoseHistory history = new PoseHistory();
    private Boolean slimProfile;
    private final WalkAnimationState serverStride = new WalkAnimationState();
    private Vec3 previousStridePosition;
    int sequence;
    int remaining;
    int cooldownUntil;
    boolean slideKeyLatch;
    boolean proneKeyLatch;
    boolean sneakKeyDown;
    boolean crouchLatched;
    boolean jumpLatch;
    Vec3 direction = Vec3.ZERO;
    Vec3 previousPosition = Vec3.ZERO;

    boolean slimProfile(Player player) {
        if (slimProfile == null) slimProfile = BodyPose.slimProfile(player);
        return slimProfile;
    }

    WalkAnimationState stride(Player player) {
        return player.level().isClientSide ? player.walkAnimation : serverStride;
    }

    void recordPose(Player player) {
        Vec3 position = player.position();
        if (history.discontinuous(position)) clearHistory();
        double delta = previousStridePosition == null ? 0 : position.subtract(previousStridePosition).horizontalDistance();
        serverStride.update(delta > 2 ? 0 : (float) Mth.clamp(delta * 4, 0, 1), .4f);
        previousStridePosition = position;
        history.add(position, BodyPose.sample(player, 1));
    }

    public PoseHistory.Motion motion(Player player, PoseHistory.Window window) {
        if (history.discontinuous(player.position())) clearHistory();
        if (!window.live() && !history.isEmpty()) return history.lookup(window);
        var frame = BodyPose.sample(player, 1);
        if (frame == null) return null;
        return window.live() ? PoseHistory.Motion.current(frame, new Vec3(player.xOld, player.yOld, player.zOld), window)
                : new PoseHistory.Motion(frame, frame.feet(), frame.feet(), frame.feet());
    }

    void clearHistory() {
        history.clear();
        previousStridePosition = null;
        serverStride.setSpeed(0);
    }

    public static SlideState get(Player player) {
        return ((Holder) player).movelikezimo$slideState();
    }

    public static boolean mutesFootsteps(Entity entity) {
        if (!(entity instanceof Holder holder)) return false;
        SlideState state = holder.movelikezimo$slideState();
        return state != null && state.prone.active();
    }

    public static boolean isSlideHeight(double height) { return Math.abs(height - SIZE.height) < 1.0E-4; }

    void setActive(Player player, boolean active) {
        if (this.active == active) return;
        this.active = active;
        player.refreshDimensions();
    }

    void finish(Player player) {
        if (!active) return;
        active = false;
        Pose pose = player.getPose();
        if ((pose == Pose.STANDING || pose == Pose.CROUCHING) && !fits(player, pose)) {
            player.setPose(fits(player, Pose.CROUCHING) ? Pose.CROUCHING : Pose.SWIMMING);
        } else player.refreshDimensions();
        remaining = 0;
        cooldownUntil = player.tickCount + COOLDOWN;
    }

    private static boolean fits(Player player, Pose pose) {
        return player.level().noCollision(player, player.getDimensions(pose).makeBoundingBox(player.position()).deflate(1.0E-5));
    }
}
