package com.movelikezimo;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = MovelikeZimo.ID, value = Dist.CLIENT)
public final class SlideDebug {
    private static final AABB SEGMENT = new AABB(-2, 0, -2, 2, 6, 2);
    private static final Map<ModelPart, AABB> PARTS = new IdentityHashMap<>();
    private static final List<Outline> OUTLINES = new ArrayList<>();
    private static ModelPart head;
    private static int legs;
    private record Outline(PoseStack transform, AABB box, boolean head) {}

    private SlideDebug() {}

    @SubscribeEvent
    public static void begin(RenderPlayerEvent.Pre event) {
        var client = Minecraft.getInstance();
        if (!client.getEntityRenderDispatcher().shouldRenderHitBoxes() || client.showOnlyReducedInfo()) return;
        if (!(event.getEntity() instanceof AbstractClientPlayer player) || player.isSpectator()) return;
        var state = SlideState.get(player);
        if (!BodyPose.usesUpright(player) && !state.active && !state.prone.active()) return;
        var model = event.getRenderer().getModel();
        boolean slim = "slim".equals(player.getModelName());
        head = model.head;
        PARTS.put(model.head, BodyPose.HEAD);
        PARTS.put(model.body, BodyPose.BODY);
        PARTS.put(model.rightArm, BodyPose.arm(false, slim));
        PARTS.put(model.leftArm, BodyPose.arm(true, slim));
        if (state.active || state.prone.active()) {
            legs = 2;
        } else {
            PARTS.put(model.rightLeg, BodyPose.LEG);
            PARTS.put(model.leftLeg, BodyPose.LEG);
        }
    }

    public static void legSegments(ModelPart upper, ModelPart lower) {
        if (legs <= 0) return;
        legs--;
        PARTS.put(upper, SEGMENT);
        PARTS.put(lower, SEGMENT);
    }

    public static void transformedPart(ModelPart part, PoseStack.Pose pose) {
        AABB box = PARTS.remove(part);
        if (box == null) return;
        var transform = new PoseStack();
        transform.last().pose().set(pose.pose());
        transform.last().normal().set(pose.normal());
        OUTLINES.add(new Outline(transform, new AABB(box.minX / 16, box.minY / 16, box.minZ / 16,
                box.maxX / 16, box.maxY / 16, box.maxZ / 16), part == head));
    }

    @SubscribeEvent
    public static void end(RenderPlayerEvent.Post event) {
        PARTS.clear();
        head = null;
        legs = 0;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        PARTS.clear();
        if (OUTLINES.isEmpty()) return;
        var source = Minecraft.getInstance().renderBuffers().bufferSource();
        var lines = RenderType.lines();
        var buffer = source.getBuffer(lines);
        for (var outline : OUTLINES) {
            LevelRenderer.renderLineBox(outline.transform(), buffer, outline.box(),
                    outline.head() ? 1 : .27f, outline.head() ? .74f : .86f, 1, 1);
        }
        OUTLINES.clear();
        source.endBatch(lines);
    }
}
