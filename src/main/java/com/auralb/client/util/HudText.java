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

    private record Label(Vec3 position, Component text, Component sub, int color, float scale,
                         boolean background, boolean panel, boolean clamp) {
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
        add(position, text, null, color, scale, background, false, false);
    }

    public static void add(Vec3 position, String text, int color, float scale, boolean background) {
        add(position, Component.literal(text), null, color, scale, background, false, false);
    }

    /**
     * Rounded panel with a title line and an optional second line, used by Waypoint and Nametags.
     * The panel is drawn above the point, so the point itself stays visible.
     */
    public static void addPanel(Vec3 position, Component title, Component sub, int color, float scale) {
        add(position, title, sub, color, scale, true, true, false);
    }

    public static void addPanel(Vec3 position, String title, String sub, int color, float scale) {
        add(position, Component.literal(title), sub == null ? null : Component.literal(sub), color,
                scale, true, true, false);
    }

    /** Same panel, but it is pushed to the screen edge when it is off screen (waypoints). */
    public static void addPanelClamped(Vec3 position, Component title, Component sub, int color,
                                       float scale) {
        add(position, title, sub, color, scale, true, true, true);
    }

    public static void addPanelClamped(Vec3 position, String title, String sub, int color,
                                       float scale) {
        add(position, Component.literal(title), sub == null ? null : Component.literal(sub), color,
                scale, true, true, true);
    }

    private static void add(Vec3 position, Component text, Component sub, int color, float scale,
                            boolean background, boolean panel, boolean clamp) {
        if (text == null || !valid) {
            return;
        }
        LABELS.add(new Label(position, text, sub, color, scale, background, panel, clamp));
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
                continue; // behind the camera
            }

            float screenX = (projected.x * 0.5f + 0.5f) * guiW;
            float screenY = (1f - (projected.y * 0.5f + 0.5f)) * guiH;
            boolean offScreen = screenX < -200 || screenY < -200
                    || screenX > guiW + 200 || screenY > guiH + 200;
            if (offScreen) {
                if (!label.clamp) {
                    continue;
                }
                // Waypoints: keep the marker on the screen edge instead of hiding it.
                screenX = Math.max(70f, Math.min(guiW - 70f, screenX));
                screenY = Math.max(40f, Math.min(guiH - 40f, screenY));
            }

            float scale = label.scale;
            int width = mc.font.width(label.text);
            if (width <= 0) {
                continue;
            }

            graphics.pose().pushMatrix();
            graphics.pose().translate(screenX, screenY);
            graphics.pose().scale(scale, scale);
            if (label.panel) {
                drawPanel(graphics, mc, label);
                graphics.pose().popMatrix();
                continue;
            }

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

    /**
     * Curved rectangle panel: a thin accent border, a dark rounded body, a title line and an
     * optional second line. The anchor point is the bottom middle, so the panel sits above it.
     */
    private static void drawPanel(GuiGraphicsExtractor graphics, Minecraft mc, Label label) {
        int accent = 0xFF000000 | (label.color & 0x00FFFFFF);
        int titleWidth = mc.font.width(label.text);
        int subWidth = label.sub == null ? 0 : mc.font.width(label.sub);
        int width = Math.max(titleWidth, subWidth) + 10;
        int height = label.sub == null ? 14 : 23;
        int x0 = -width / 2;
        int y0 = -height - 4;

        roundedFill(graphics, x0 - 1, y0 - 1, width + 2, height + 2, 6,
                ColorUtil.withAlpha(accent, 210));
        roundedFill(graphics, x0, y0, width, height, 5, 0xE60C1018);
        roundedFill(graphics, x0 + 3, y0, width - 6, 1, 0, ColorUtil.withAlpha(accent, 140));

        graphics.text(mc.font, label.text, -titleWidth / 2, y0 + 3, 0xFFF2F5FA, true);
        if (label.sub != null) {
            graphics.text(mc.font, label.sub, -subWidth / 2, y0 + 12, 0xFFA9B4C8, true);
        }
    }
}
