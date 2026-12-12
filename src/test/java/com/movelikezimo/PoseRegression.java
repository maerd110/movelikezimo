package com.movelikezimo;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Pure geometry and tick history, without a game client, world or mod loader. */
public final class PoseRegression {
    private static final SlidePose.Part HEAD = new SlidePose.Part(Vec3.ZERO, 0, 0, 0, BodyPose.HEAD, true);
    private static int checks;

    public static void main(String[] args) {
        staticHits();
        movingPlayers();
        turnsAndHistory();
        sweepGeometry();
        slideAndCrouch();
        System.out.println("Pose regression passed: " + checks + " checks");
    }

    private static void check(boolean ok, String description) {
        if (!ok) throw new AssertionError(description);
        checks++;
    }

    private static void close(double actual, double expected, String description) {
        check(Math.abs(actual - expected) < 1e-6, description + " expected " + expected + ", got " + actual);
    }

    private static void add(PoseHistory h, double x) {
        Vec3 feet = new Vec3(x, 0, 0);
        h.add(feet, new BodyPose.Frame(feet, 0, List.of(HEAD)));
    }

    private static SlidePose.Hit shot(PoseHistory.Motion m, double x) {
        return m.clip(new Vec3(x, 1.62, -2), new Vec3(x, 1.62, 2));
    }

    private static void staticHits() {
        var history = new PoseHistory();
        var window = PoseHistory.Window.of(100, 1000, 3);
        check(history.lookup(window) == null, "empty history");
        add(history, 0);
        var still = history.lookup(window);
        check(shot(still, 0).headshot(), "stationary center");
        check(shot(still, .25) == null, "no fallback to the large standing box");
        Vec3 inside = new Vec3(0, 1.62, 0);
        check(still.clip(inside, inside.add(0, 0, 1)).position().equals(inside), "start inside");
        check(still.clip(inside.add(0, 0, -2), inside.add(0, 0, -.3)) == null, "blocked by cover");
    }

    private static void movingPlayers() {
        var h = new PoseHistory();
        for (int i = -6; i <= 2; i++) add(h, i * .15);
        var normal = h.lookup(PoseHistory.Window.of(100, 1000, 3));
        close(normal.pose().feet().x, 0, "network rewind");
        close(normal.first().x, -.3, "compensation start");
        close(normal.last().x, -.15, "compensation end");
        check(shot(normal, -.375).headshot(), "lateral miss from 0.1.10");
        check(shot(normal, -.55) == null, "no hit beyond swept head");
        var from = new Vec3(-.8, 1.62, -2);
        var to = new Vec3(.05, 1.62, 2);
        check(normal.pose().clip(from, to) == null, "old pose misses oblique line");
        var hit = normal.clip(from, to);
        check(hit != null && hit.headshot(), "oblique line through shifted head");
        close(hit.position().subtract(from).cross(to.subtract(from)).length(), 0, "hit stays on actual ray");
        var fraction = h.lookup(PoseHistory.Window.of(125, 1000, 3));
        close(fraction.first().x, -.375, "fractional ping");
        close(fraction.last().x, -.225, "fractional end");
        close(h.lookup(PoseHistory.Window.of(100, 1000, 4)).first().x, -.15, "TaCZ offset");
        close(h.lookup(PoseHistory.Window.of(0, 1000, 3)).first().x, 0, "no ping rewind");
        check(PoseHistory.Window.of(200, 1000, 3).searchPadding() >= 6 * .64, "fast slide candidate reach");
    }

    private static void turnsAndHistory() {
        var h = new PoseHistory();
        for (double x : new double[]{0, .4, 0, 0, 0}) add(h, x);
        var turn = h.lookup(PoseHistory.Window.of(25, 1000, 3.0));
        close(turn.first().x, .2, "turn before stop");
        close(turn.last().x, 0, "no overshoot");
        var reverse = h.lookup(PoseHistory.Window.of(75, 1000, 3));
        close(reverse.pivot().x, .4, "intervening tick at reversal");
        check(shot(reverse, .6) != null, "reversal covers actual apex");
        check(shot(reverse, -.2) == null, "no extrapolated ghost across reversal");
        add(h, 10);
        close(h.lookup(PoseHistory.Window.of(100, 1000, 3)).first().x, 10, "teleport breaks history");
        h.add(new Vec3(10, 0, 0), null);
        check(h.lookup(PoseHistory.Window.of(0, 1000, 3)) == null, "unsupported pose defers to TaCZ");
        h.clear();
        for (int i = 0; i < 65; i++) add(h, i * .1);
        close(h.lookup(PoseHistory.Window.of(5000, 1000, 3)).first().x, 4.5, "configured history limit");
        close(h.lookup(PoseHistory.Window.of(5000, 5000, 3)).first().x, 2.5, "ring wrap");
        close(h.lookup(PoseHistory.Window.of(0, 1000, 100)).last().x, 6.5, "bounded future prediction");
        var capped = h.lookup(PoseHistory.Window.of(500, 250, 3));
        close(capped.last().x - capped.first().x, .1, "keep full sweep at ping cap");
        var live = PoseHistory.Window.current(3);
        var pose = new BodyPose.Frame(new Vec3(1, 0, 0), 0, List.of(HEAD));
        close(PoseHistory.Motion.current(pose, pose.feet(), live).first().x, 1, "no stale frame when disabled");
        close(PoseHistory.Motion.current(pose, new Vec3(.9, 0, 0), live).first().x, .8, "live velocity only");
        close(PoseHistory.Motion.current(pose, new Vec3(10, 0, 0), live).first().x, 1, "no teleport extrapolation");
    }

    private static void sweepGeometry() {
        AABB box = new AABB(-1, -1, -1, 1, 1, 1);
        Vec3 d = new Vec3(4, 0, 4);
        close(SweptBox.entry(box, new Vec3(2, -2, 2), new Vec3(2, 2, 2), d), .25, "diagonal entry");
        check(Double.isInfinite(SweptBox.entry(box, new Vec3(4, -2, 0), new Vec3(4, 2, 0), d)),
                "empty corner of swept AABB");
        close(SweptBox.entry(box, new Vec3(0, 0, 3), Vec3.ZERO, Vec3.ZERO), 2.0 / 3, "negative direction");
        var body = new SlidePose.Part(new Vec3(0, 0, 5), 0, 0, 0, BodyPose.HEAD, false);
        var hit = SlidePose.sweep(new Vec3(0, 1.62, -2), new Vec3(0, 1.62, 2),
                Vec3.ZERO, new Vec3(.4, 0, 0), 0, List.of(HEAD, body));
        check(hit != null && !hit.headshot(), "nearest part wins regardless of list order");
    }

    private static void slideAndCrouch() {
        for (boolean slim : new boolean[]{false, true}) {
            var parts = SlidePose.parts(0, -1.5f, -.3f, 0, slim);
            check(parts.size() == 8, "all sliding limbs");
            var arm = parts.get(7);
            close(arm.bounds().getXsize(), slim ? 3 : 4, "right arm width");
            Vec3 hand = SlidePose.toWorld(arm.toModel(new Vec3(-1, 9, 0)), Vec3.ZERO, 63);
            Vec3 end = hand.add(.01, 0, 0);
            check(SlidePose.clip(hand, end, Vec3.ZERO, 63, parts.subList(0, 7)) == null, "isolated right hand");
            var hit = SlidePose.clip(hand, end, Vec3.ZERO, 63, parts);
            check(hit != null && !hit.headshot(), "right hand counts as body");
        }
        var origin = SlidePose.toWorld(Vec3.ZERO, Vec3.ZERO, 0);
        var crouch = SlidePose.toWorld(new Vec3(0, SlidePose.CROUCH_MODEL_Y, 0), Vec3.ZERO, 0);
        close(origin.y - crouch.y, .125, "crouch render offset");
    }
}
