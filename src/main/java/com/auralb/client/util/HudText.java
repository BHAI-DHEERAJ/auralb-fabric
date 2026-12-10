package com.auralb.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/**
 * 26.3 has no immediate-mode world text. Labels are queued while the world pass runs and
 * projected to screen space in the HUD pass, which also makes them readable through walls.
 */
public final class HudText {

    private record Label(Vec3 position, Component text, int color, float scale, boolean background) {
    }

    private static final List<Label> LABELS = new ArrayList<>();
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Matrix4f VIEW_ROTATION = new Matrix4f();
    private static final Matrix4f COMBINED = new Matrix4f();
    private static Vec3 camera = Vec3.ZERO;
    private static boolean valid;

    private HudText() {
    }

    public static void beginFrame(CameraRenderState state) {
        PROJECTION.set(state.projectionMatrix);
        VIEW_ROTATION.set(state.viewRotationMatrix);
        COMBINED.set(PROJECTION).mul(VIEW_ROTATION);
        camera = state.pos;
        valid = true;
        LABELS.clear();
    }

    public static void add(Vec3 position, Component text, int color, float scale, boolean background) {
        if (text == null || !valid) {
            return;
        }
        LABELS.add(new Label(position, text, color, scale, background));
    }

    public static void add(Vec3 position, String text, int color, float scale, boolean background) {
        add(position, Component.literal(text), color, scale, background);
    }

    /** Rounded fill for label panels; rows are inset so the corners read as curved. */
    private static void roundedFill(GuiGraphicsExtractor graphics, int x, int y, int w, int h,
                                    int radius, int color) {
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        if (r == 0) {
            graphics.fill(x, y, x + w, y + h, color);
            return;
        }
        graphics.fill(x, y + r, x + w, y + h - r, color);
        graphics.fill(x + r, y, x + w - r, y + r, color);
        graphics.fill(x + r, y + h - r, x + w - r, y + h, color);
        for (int row = 0; row < r; row++) {
            double dy = r - row - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(Math.max(0, r * (double) r - dy * dy)));
            graphics.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
            graphics.fill(x + inset, y + h - row - 1, x + w - inset, y + h - row, color);
        }
    }

    public static void render(GuiGraphicsExtractor graphics) {
        if (!valid || LABELS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.font == null) {
            return;
        }
        float guiW = graphics.guiWidth();
        float guiH = graphics.guiHeight();

        for (Label label : LABELS) {
            Vector4f projected = new Vector4f(
                    (float) (label.position.x - camera.x),
                    (float) (label.position.y - camera.y),
                    (float) (label.position.z - camera.z),
                    1f);
            COMBINED.transformProject(projected);
            if (projected.w <= 0.0001f) {
                continue;
            }

            float screenX = (projected.x * 0.5f + 0.5f) * guiW;
            float screenY = (1f - (projected.y * 0.5f + 0.5f)) * guiH;
            if (screenX < -200 || screenY < -200 || screenX > guiW + 200 || screenY > guiH + 200) {
                continue;
            }

            float scale = label.scale;
            int width = mc.font.width(label.text);
            if (width <= 0) {
                continue;
            }

            graphics.pose().pushMatrix();
            graphics.pose().translate(screenX, screenY);
            graphics.pose().scale(scale, scale);
            if (label.background) {
                int x0 = -width / 2 - 4;
                int y0 = -3;
                int w = width + 8;
                int h = 13;
                roundedFill(graphics, x0, y0, w, h, 4, 0x9910151E);
                roundedFill(graphics, x0, y0, w, 1, 0, label.color & 0x00FFFFFF | 0x55000000);
            }
            graphics.text(mc.font, label.text, -width / 2, 0, label.color, true);
            graphics.pose().popMatrix();
        }
    }
}
