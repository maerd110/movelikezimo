package com.movelikezimo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector4f;

public final class ProneHands {
    private ProneHands() {}

    public static void moveGunLeftArm(LocalPlayer player, PoseStack pose) {
        var client = Minecraft.getInstance();
        if (client.getCameraEntity() != player || player.isSpectator()) return;
        var prone = SlideState.get(player).prone;
        if (!prone.active()) return;

        float amount = withdrawal(prone.progress(client.getFrameTime()));
        if (amount <= 0) return;
        moveBelowLeftEdge(pose.last().pose(), amount);
    }

    private static void moveBelowLeftEdge(Matrix4f arm, float amount) {
        var projection = RenderSystem.getProjectionMatrix();
        var corner = new Vector4f();
        float left = 0;
        float down = 0;
        // Include the baked left-arm pivot, sleeve and a margin for layered skins.
        for (int i = 0; i < 8; i++) {
            float x = (i & 1) == 0 ? .06f : .62f;
            float y = (i & 2) == 0 ? -.18f : .89f;
            float z = (i & 4) == 0 ? -.24f : .24f;
            arm.transform(corner.set(x, y, z, 1));
            projection.transform(corner);
            float edge = -1.03f * Math.abs(corner.w);
            left = Math.min(left, (edge - corner.x) / projection.m00());
            down = Math.min(down, (edge - corner.y) / projection.m11());
        }
        arm.translateLocal(left * amount, down * amount, 0);
    }

    static float withdrawal(float progress) {
        return ease((progress - .10f) / .36f) * (1 - ease((progress - .69f) / .30f));
    }

    private static float ease(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
