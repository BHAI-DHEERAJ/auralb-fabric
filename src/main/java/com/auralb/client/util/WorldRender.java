package com.auralb.client.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 3D drawing for 26.3.
 *
 * <p>26.x renders the level through a frame graph: the main render pass is already open while the
 * level render events fire, so uploading our own vertex buffers there is illegal
 * ("Close the existing render pass before performing additional commands"). Instead the geometry is
 * submitted through the level's {@link SubmitNodeCollector} during the collection phase, which lets
 * vanilla batch, upload and draw it inside the pass for us.</p>
 *
 * <p>Two render types are registered: one that respects the depth buffer, and one with the depth
 * test disabled for through-walls ESP.</p>
 */
public final class WorldRender {

    private static RenderType depthType;
    private static RenderType xrayType;

    private WorldRender() {
    }

    public static void init() {
        RenderPipeline depthPipeline = RenderPipelines.register(RenderPipeline
                .builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("auralb", "pipeline/overlay_respect_depth"))
                .build());

        RenderPipeline xrayPipeline = RenderPipelines.register(RenderPipeline
                .builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("auralb", "pipeline/overlay_through_walls"))
                .withDepthStencilState(Optional.empty())
                .build());

        depthType = createRenderType("auralb:overlay_respect_depth", depthPipeline);
        xrayType = createRenderType("auralb:overlay_through_walls", xrayPipeline);
    }

    /**
     * {@code RenderType.create} is package private, so it is called reflectively once at startup.
     * If that ever fails the vanilla debug box type is used and ESP simply respects the depth buffer.
     */
    private static RenderType createRenderType(String name, RenderPipeline pipeline) {
        try {
            Method create = RenderType.class.getDeclaredMethod("create", String.class, RenderSetup.class);
            create.setAccessible(true);
            return (RenderType) create.invoke(null, name, RenderSetup.builder(pipeline).createRenderSetup());
        } catch (Throwable throwable) {
            com.auralb.client.AuraLB.LOGGER.warn("Could not create render type {}; falling back to debug boxes", name);
            return null;
        }
    }

    public static Frame begin(LevelRenderContext context) {
        CameraRenderState camera = context.levelState().cameraRenderState;
        return new Frame(context, camera.pos);
    }

    /** One frame of queued primitives. Not thread safe; only used on the render thread. */
    public static final class Frame {

        private final LevelRenderContext context;
        private final Vec3 camera;
        private final List<Quad> depthQuads = new ArrayList<>();
        private final List<Quad> xrayQuads = new ArrayList<>();

        private Frame(LevelRenderContext context, Vec3 camera) {
            this.context = context;
            this.camera = camera;
        }

        public Vec3 camera() {
            return camera;
        }

        public void box(AABB box, int fillColor, int outlineColor, float outlineWidth, boolean throughWalls) {
            fill(box, fillColor, throughWalls);
            outline(box, outlineColor, outlineWidth, throughWalls);
        }

        public void fill(AABB box, int color, boolean throughWalls) {
            if ((color >>> 24) == 0) {
                return;
            }
            addBoxQuads(box, color, throughWalls);
        }

        public void outline(AABB box, int color, float width, boolean throughWalls) {
            if ((color >>> 24) == 0) {
                return;
            }
            double t = Math.max(0.006, width * 0.006);
            double x1 = box.minX, y1 = box.minY, z1 = box.minZ;
            double x2 = box.maxX, y2 = box.maxY, z2 = box.maxZ;

            // 12 edges, each drawn as a thin prism so the outline has thickness without
            // relying on GPU line width, which 26.x pipelines do not expose.
            edge(x1, y1, z1, x2, y1, z1, t, color, throughWalls);
            edge(x2, y1, z1, x2, y1, z2, t, color, throughWalls);
            edge(x2, y1, z2, x1, y1, z2, t, color, throughWalls);
            edge(x1, y1, z2, x1, y1, z1, t, color, throughWalls);

            edge(x1, y2, z1, x2, y2, z1, t, color, throughWalls);
            edge(x2, y2, z1, x2, y2, z2, t, color, throughWalls);
            edge(x2, y2, z2, x1, y2, z2, t, color, throughWalls);
            edge(x1, y2, z2, x1, y2, z1, t, color, throughWalls);

            edge(x1, y1, z1, x1, y2, z1, t, color, throughWalls);
            edge(x2, y1, z1, x2, y2, z1, t, color, throughWalls);
            edge(x2, y1, z2, x2, y2, z2, t, color, throughWalls);
            edge(x1, y1, z2, x1, y2, z2, t, color, throughWalls);
        }

        public void line(Vec3 from, Vec3 to, int color, float width, boolean throughWalls) {
            if ((color >>> 24) == 0) {
                return;
            }
            Vec3 direction = to.subtract(from);
            Vec3 middle = from.add(to).scale(0.5);
            Vec3 view = camera.subtract(middle);
            if (direction.lengthSqr() < 1.0E-7 || view.lengthSqr() < 1.0E-7) {
                return;
            }
            Vec3 side = direction.cross(view);
            if (side.lengthSqr() < 1.0E-7) {
                side = new Vec3(0.01, 0.0, 0.0);
            } else {
                side = side.normalize().scale(Math.max(0.008, width * 0.008));
            }
            addQuad(from.add(side), from.subtract(side), to.subtract(side), to.add(side),
                    color, throughWalls);
        }

        /**
         * Tracer look: a soft wide glow, a bright core and a pulse that runs from start to end.
         * The pulse position comes from the wall clock, so every tracer moves together.
         */
        public void tracer(Vec3 from, Vec3 to, int color, float width, boolean throughWalls) {
            if ((color >>> 24) == 0) {
                return;
            }
            Vec3 delta = to.subtract(from);
            if (delta.lengthSqr() < 1.0E-5) {
                return;
            }
            int core = ColorUtil.lerp(color, 0xFFFFFFFF, 0.3f);
            line(from, to, ColorUtil.withAlpha(color, 34), width * 3.6f, throughWalls);
            line(from, to, ColorUtil.withAlpha(core, 90), width * 1.9f, throughWalls);
            line(from, to, core, width, throughWalls);

            double phase = (System.currentTimeMillis() % 1600L) / 1600.0;
            double head = 0.06 + phase * 0.88;
            double tail = Math.max(0.0, head - 0.14);
            Vec3 tailPoint = from.add(delta.scale(tail));
            Vec3 headPoint = from.add(delta.scale(head));
            int spark = ColorUtil.withAlpha(0xFFFFFFFF, 210);
            line(tailPoint, headPoint, ColorUtil.withAlpha(color, 70), width * 2.6f, throughWalls);
            line(tailPoint, headPoint, spark, width * 1.3f, throughWalls);
        }

        public void cross(Vec3 point, float size, int color, boolean throughWalls) {
            double s = size;
            line(point.add(-s, 0, 0), point.add(s, 0, 0), color, 1.5f, throughWalls);
            line(point.add(0, -s, 0), point.add(0, s, 0), color, 1.5f, throughWalls);
            line(point.add(0, 0, -s), point.add(0, 0, s), color, 1.5f, throughWalls);
        }

        /** Queues a HUD-projected world label (drawn in the HUD pass, so it is always readable). */
        public void label(Vec3 position, Component text, int color, float scale, boolean background) {
            HudText.add(position, text, color, scale, background);
        }

        public void label(Vec3 position, String text, int color, float scale, boolean background) {
            HudText.add(position, text, color, scale, background);
        }

        /** Curved rectangle panel with a title line and an optional second line. */
        public void panelLabel(Vec3 position, String title, String sub, int color, float scale) {
            HudText.addPanel(position, title, sub, color, scale);
        }

        /** Panel that stays on the screen edge when its point is off screen. */
        public void panelLabelClamped(Vec3 position, String title, String sub, int color,
                                      float scale) {
            HudText.addPanelClamped(position, title, sub, color, scale);
        }

        private void edge(double x1, double y1, double z1, double x2, double y2, double z2,
                          double t, int color, boolean throughWalls) {
            AABB thin = new AABB(
                    Math.min(x1, x2) - t, Math.min(y1, y2) - t, Math.min(z1, z2) - t,
                    Math.max(x1, x2) + t, Math.max(y1, y2) + t, Math.max(z1, z2) + t);
            addBoxQuads(thin, color, throughWalls);
        }

        private void addBoxQuads(AABB b, int color, boolean throughWalls) {
            Vec3 p000 = new Vec3(b.minX, b.minY, b.minZ);
            Vec3 p001 = new Vec3(b.minX, b.minY, b.maxZ);
            Vec3 p010 = new Vec3(b.minX, b.maxY, b.minZ);
            Vec3 p011 = new Vec3(b.minX, b.maxY, b.maxZ);
            Vec3 p100 = new Vec3(b.maxX, b.minY, b.minZ);
            Vec3 p101 = new Vec3(b.maxX, b.minY, b.maxZ);
            Vec3 p110 = new Vec3(b.maxX, b.maxY, b.minZ);
            Vec3 p111 = new Vec3(b.maxX, b.maxY, b.maxZ);

            addQuad(p000, p001, p011, p010, color, throughWalls); // west
            addQuad(p100, p110, p111, p101, color, throughWalls); // east
            addQuad(p000, p010, p110, p100, color, throughWalls); // north
            addQuad(p001, p101, p111, p011, color, throughWalls); // south
            addQuad(p000, p100, p101, p001, color, throughWalls); // bottom
            addQuad(p010, p011, p111, p110, color, throughWalls); // top
        }

        private void addQuad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, boolean throughWalls) {
            Quad quad = new Quad(a, b, c, d, color);
            if (throughWalls) {
                xrayQuads.add(quad);
            } else {
                depthQuads.add(quad);
            }
        }

        public void flush() {
            HudText.beginFrame(context.levelState().cameraRenderState);

            PoseStack pose = context.poseStack();
            SubmitNodeCollector collector = context.submitNodeCollector();

            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);
            submit(collector, pose, depthQuads, depthType);
            submit(collector, pose, xrayQuads, xrayType);
            pose.popPose();
        }

        private static void submit(SubmitNodeCollector collector, PoseStack pose, List<Quad> quads,
                                   RenderType type) {
            if (quads.isEmpty() || collector == null) {
                return;
            }
            RenderType renderType = type != null ? type : RenderTypes.debugFilledBox();
            List<Quad> snapshot = List.copyOf(quads);
            collector.submitCustomGeometry(pose, renderType, (poseEntry, vertices) -> {
                for (Quad quad : snapshot) {
                    vertex(vertices, poseEntry, quad.a, quad.color);
                    vertex(vertices, poseEntry, quad.b, quad.color);
                    vertex(vertices, poseEntry, quad.c, quad.color);
                    vertex(vertices, poseEntry, quad.d, quad.color);
                }
            });
        }

        private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, Vec3 position, int color) {
            vertices.addVertex(pose, (float) position.x, (float) position.y, (float) position.z)
                    .setColor(color);
        }
    }

    private record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
    }

    /** Kept so callers can still translate with the camera matrix if they need to. */
    public static Matrix4fc cameraRelative(Matrix4fc matrix) {
        return matrix;
    }
}
