package com.auralb.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

public final class TextRender {

    private TextRender() {
    }

    /**
     * Draws a camera-facing label at a world position. The matrix stack is NOT
     * translated by the camera here, so callers pass world coordinates and this
     * method applies {@code -cameraPos} itself through a local stack.
     */
    public static void billboard(MatrixStack matrices, Camera camera, Vec3d position, Text text,
                                 int color, float scale, boolean shadow) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Vec3d cameraPos = camera.getPos();

        matrices.push();
        matrices.translate(position.x - cameraPos.x, position.y - cameraPos.y, position.z - cameraPos.z);
        matrices.multiply(camera.getRotation());
        matrices.scale(-0.025f * scale, -0.025f * scale, 0.025f * scale);

        TextRenderer renderer = mc.textRenderer;
        float width = renderer.getWidth(text);
        VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();
        renderer.draw(text, -width / 2f, 0f, color, shadow,
                matrices.peek().getPositionMatrix(), consumers,
                TextRenderer.TextLayerType.SEE_THROUGH, 0, 0xF000F0);
        consumers.draw();
        matrices.pop();
    }
}
