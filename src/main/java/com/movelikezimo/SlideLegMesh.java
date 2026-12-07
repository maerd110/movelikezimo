package com.movelikezimo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.core.Direction;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.lang.reflect.Method;

public final class SlideLegMesh {
    public interface Holder {
        void movelikezimo$setLegMesh(SlideLegMesh mesh);
        SlideLegMesh movelikezimo$getLegMesh();
    }

    private static final Set<Direction> THIGH_FACES = EnumSet.allOf(Direction.class);
    private static final Set<Direction> SHIN_FACES = EnumSet.complementOf(EnumSet.of(Direction.UP));
    public static final SlideLegMesh LEFT_SKIN = skin(true, 16, 48, 0);
    public static final SlideLegMesh LEFT_PANTS = skin(true, 0, 48, .25f);
    public static final SlideLegMesh RIGHT_SKIN = skin(false, 0, 16, 0);
    public static final SlideLegMesh RIGHT_PANTS = skin(false, 0, 32, .25f);
    private static final SlideLegMesh LEFT_LEGGINGS = armor(true, .5f);
    private static final SlideLegMesh RIGHT_LEGGINGS = armor(false, .5f);
    private static final SlideLegMesh LEFT_BOOT = armor(true, 1);
    private static final SlideLegMesh RIGHT_BOOT = armor(false, 1);

    private final ModelPart thigh;
    private final ModelPart shin;

    private static SlideLegMesh skin(boolean left, int u, int v, float inflate) {
        return new SlideLegMesh(left, u, v, inflate, false, 64);
    }

    private static SlideLegMesh armor(boolean left, float inflate) {
        return new SlideLegMesh(left, 0, 16, inflate, left, 32);
    }

    private SlideLegMesh(boolean left, int u, int v, float inflate, boolean mirror, int textureHeight) {
        thigh = segment(left ? SlidePose.LEFT_THIGH : SlidePose.RIGHT_THIGH,
                List.of(cube(u, v, inflate, mirror, textureHeight, THIGH_FACES)));
        shin = segment(left ? SlidePose.LEFT_SHIN : SlidePose.RIGHT_SHIN,
                List.of(cube(u, v + 6, inflate, mirror, textureHeight, SHIN_FACES),
                        cube(u, v, inflate, mirror, textureHeight, Set.of(Direction.UP))));
    }

    private static ModelPart.Cube cube(int u, int v, float inflate, boolean mirror, int textureHeight, Set<Direction> faces) {
        return new ModelPart.Cube(u, v, -2, 0, -2, 4, 6, 4, inflate, inflate, inflate, mirror, 64, textureHeight, faces);
    }

    private static ModelPart segment(SlidePose.Part pose, List<ModelPart.Cube> cubes) {
        var model = new ModelPart(cubes, Map.of());
        place(model, pose);
        return model;
    }

    public static void place(ModelPart model, SlidePose.Part part) {
        model.setPos((float) part.pivot().x, (float) part.pivot().y, (float) part.pivot().z);
        model.setRotation(part.pitch(), part.yaw(), part.roll());
        model.xScale = model.yScale = model.zScale = 1;
    }

    public static void set(ModelPart part, SlideLegMesh mesh) {
        ((Holder) (Object) part).movelikezimo$setLegMesh(mesh);
    }

    public static void setPants(ModelPart part, SlideLegMesh mesh) {
        // The injected 3D layer can draw and cancel ModelPart.render before our split mesh gets a turn.
        SkinLayers.clear(part);
        set(part, mesh);
    }

    public static void poseSkin(List<SlidePose.Part> parts) {
        pose(RIGHT_SKIN, parts, 4);
        pose(RIGHT_PANTS, parts, 4);
        pose(LEFT_SKIN, parts, 6);
        pose(LEFT_PANTS, parts, 6);
    }

    public static void resetSkin() {
        for (var leg : List.of(RIGHT_SKIN, RIGHT_PANTS)) leg.pose(SlidePose.RIGHT_THIGH, SlidePose.RIGHT_SHIN);
        for (var leg : List.of(LEFT_SKIN, LEFT_PANTS)) leg.pose(SlidePose.LEFT_THIGH, SlidePose.LEFT_SHIN);
    }

    public static void poseArmor(List<SlidePose.Part> parts, boolean leggings) {
        pose(leggings ? RIGHT_LEGGINGS : RIGHT_BOOT, parts, 4);
        pose(leggings ? LEFT_LEGGINGS : LEFT_BOOT, parts, 6);
    }

    public static void resetArmor(boolean leggings) {
        (leggings ? RIGHT_LEGGINGS : RIGHT_BOOT).pose(SlidePose.RIGHT_THIGH, SlidePose.RIGHT_SHIN);
        (leggings ? LEFT_LEGGINGS : LEFT_BOOT).pose(SlidePose.LEFT_THIGH, SlidePose.LEFT_SHIN);
    }

    private static void pose(SlideLegMesh mesh, List<SlidePose.Part> parts, int start) {
        mesh.pose(parts.get(start), parts.get(start + 1));
    }

    private void pose(SlidePose.Part upper, SlidePose.Part lower) {
        place(thigh, upper);
        place(shin, lower);
    }

    public static void setArmor(HumanoidModel<?> model, boolean active, boolean leggings) {
        set(model.leftLeg, !active ? null : leggings ? LEFT_LEGGINGS : LEFT_BOOT);
        set(model.rightLeg, !active ? null : leggings ? RIGHT_LEGGINGS : RIGHT_BOOT);
    }

    public void render(PoseStack pose, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a) {
        SlideDebug.legSegments(thigh, shin);
        thigh.render(pose, buffer, light, overlay, r, g, b, a);
        shin.render(pose, buffer, light, overlay, r, g, b, a);
    }

    private static final class SkinLayers {
        private static final Method SET_MESH = findSetter();

        private static Method findSetter() {
            try {
                Class<?> injector = Class.forName("dev.tr7zw.skinlayers.accessor.ModelPartInjector");
                Class<?> mesh = Class.forName("dev.tr7zw.skinlayers.api.Mesh");
                Class<?> offset = Class.forName("dev.tr7zw.skinlayers.api.OffsetProvider");
                return injector.getMethod("setInjectedMesh", mesh, offset);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return null;
            }
        }

        private static void clear(ModelPart part) {
            if (SET_MESH == null || !SET_MESH.getDeclaringClass().isInstance(part)) return;
            try {
                SET_MESH.invoke(part, null, null);
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException("Cannot replace the injected 3D pants mesh during a slide", failure);
            }
        }
    }
}
