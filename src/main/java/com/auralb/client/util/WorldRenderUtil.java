package com.auralb.client.util;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Immediate-mode world rendering.
 *
 * <p>Callers must push a matrix stack and translate it by {@code -cameraPos} before
 * calling these helpers, then pop afterwards. Coordinates below are world coordinates.</p>
 */
public final class WorldRenderUtil {

    private WorldRenderUtil() {
    }

    private static void begin() {
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
    }

    private static void end() {
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void box(MatrixStack matrices, Box box, int strokeColor, int fillColor) {
        if ((fillColor >>> 24) != 0) {
            fill(matrices, box, fillColor);
        }
        if ((strokeColor >>> 24) != 0) {
            outline(matrices, box, strokeColor);
        }
    }

    public static void fill(MatrixStack matrices, Box box, int color) {
        begin();
        BufferBuilder buffer = Tessellator.getInstance()
                .begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        MatrixStack.Entry entry = matrices.peek();
        float x1 = (float) box.minX;
        float y1 = (float) box.minY;
        float z1 = (float) box.minZ;
        float x2 = (float) box.maxX;
        float y2 = (float) box.maxY;
        float z2 = (float) box.maxZ;

        // bottom
        quad(buffer, entry, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, color);
        // top
        quad(buffer, entry, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, color);
        // north
        quad(buffer, entry, x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, color);
        // south
        quad(buffer, entry, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, color);
        // west
        quad(buffer, entry, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, color);
        // east
        quad(buffer, entry, x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, color);

        BufferRenderer.drawWithGlobalProgram(buffer.end());
        end();
    }

    public static void outline(MatrixStack matrices, Box box, int color) {
        outline(matrices, box, color, 1.5f);
    }

    public static void outline(MatrixStack matrices, Box box, int color, float width) {
        begin();
        RenderSystem.lineWidth(width);
        BufferBuilder buffer = Tessellator.getInstance()
                .begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        MatrixStack.Entry entry = matrices.peek();
        float x1 = (float) box.minX;
        float y1 = (float) box.minY;
        float z1 = (float) box.minZ;
        float x2 = (float) box.maxX;
        float y2 = (float) box.maxY;
        float z2 = (float) box.maxZ;

        // bottom
        edge(buffer, entry, x1, y1, z1, x2, y1, z1, color);
        edge(buffer, entry, x2, y1, z1, x2, y1, z2, color);
        edge(buffer, entry, x2, y1, z2, x1, y1, z2, color);
        edge(buffer, entry, x1, y1, z2, x1, y1, z1, color);
        // top
        edge(buffer, entry, x1, y2, z1, x2, y2, z1, color);
        edge(buffer, entry, x2, y2, z1, x2, y2, z2, color);
        edge(buffer, entry, x2, y2, z2, x1, y2, z2, color);
        edge(buffer, entry, x1, y2, z2, x1, y2, z1, color);
        // pillars
        edge(buffer, entry, x1, y1, z1, x1, y2, z1, color);
        edge(buffer, entry, x2, y1, z1, x2, y2, z1, color);
        edge(buffer, entry, x2, y1, z2, x2, y2, z2, color);
        edge(buffer, entry, x1, y1, z2, x1, y2, z2, color);

        BufferRenderer.drawWithGlobalProgram(buffer.end());
        end();
    }

    public static void line(MatrixStack matrices, Vec3d from, Vec3d to, int color, float width) {
        begin();
        RenderSystem.lineWidth(width);
        BufferBuilder buffer = Tessellator.getInstance()
                .begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        MatrixStack.Entry entry = matrices.peek();
        edge(buffer, entry, (float) from.x, (float) from.y, (float) from.z,
                (float) to.x, (float) to.y, (float) to.z, color);
        BufferRenderer.drawWithGlobalProgram(buffer.end());
        end();
    }

    /** Small cross drawn at a point, used by AutoMine to mark the current target. */
    public static void cross(MatrixStack matrices, Vec3d point, float size, int color) {
        line(matrices, point.add(-size, 0, 0), point.add(size, 0, 0), color, 1.5f);
        line(matrices, point.add(0, -size, 0), point.add(0, size, 0), color, 1.5f);
        line(matrices, point.add(0, 0, -size), point.add(0, 0, size), color, 1.5f);
    }

    private static void edge(BufferBuilder buffer, MatrixStack.Entry entry,
                             float x1, float y1, float z1, float x2, float y2, float z2, int color) {
        buffer.vertex(entry, x1, y1, z1).color(color);
        buffer.vertex(entry, x2, y2, z2).color(color);
    }

    private static void quad(BufferBuilder buffer, MatrixStack.Entry entry,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4, int color) {
        buffer.vertex(entry, x1, y1, z1).color(color);
        buffer.vertex(entry, x2, y2, z2).color(color);
        buffer.vertex(entry, x3, y3, z3).color(color);
        buffer.vertex(entry, x4, y4, z4).color(color);
    }
}
