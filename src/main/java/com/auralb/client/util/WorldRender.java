package com.auralb.client.util;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * 3D drawing for 26.3.
 *
 * <p>Minecraft 26.x split rendering into extraction and drawing phases and removed the old
 * immediate-mode {@code BufferRenderer} path. Every frame this class collects camera-relative
 * quads, then uploads them through a {@link StagedVertexBuffer} and executes them with a
 * {@code RenderPass} of our own. Two pipelines are used: one that respects the depth buffer
 * (occluded by terrain) and one with depth testing disabled, for through-walls ESP.</p>
 */
public final class WorldRender {

    private static RenderPipeline depthPipeline;
    private static RenderPipeline xrayPipeline;

    private static StagedVertexBuffer depthBuffer;
    private static StagedVertexBuffer xrayBuffer;

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private WorldRender() {
    }

    public static void init() {
        depthPipeline = RenderPipelines.register(RenderPipeline
                .builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("auralb", "pipeline/esp_respect_depth"))
                .build());

        xrayPipeline = RenderPipelines.register(RenderPipeline
                .builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("auralb", "pipeline/esp_through_walls"))
                .withDepthStencilState(Optional.empty())
                .build());

        depthBuffer = new StagedVertexBuffer(() -> "AuraLB world depth", RenderType.SMALL_BUFFER_SIZE);
        xrayBuffer = new StagedVertexBuffer(() -> "AuraLB world xray", RenderType.SMALL_BUFFER_SIZE);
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
            double t = Math.max(0.008, width * 0.008);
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
                side = side.normalize().scale(Math.max(0.008, width * 0.01));
            }
            addQuad(from.add(side), from.subtract(side), to.subtract(side), to.add(side),
                    color, throughWalls);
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
            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);
            Matrix4fc matrix = pose.last().pose();

            draw(depthQuads, depthPipeline, depthBuffer, matrix);
            draw(xrayQuads, xrayPipeline, xrayBuffer, matrix);

            pose.popPose();
        }
    }

    private static void draw(List<Quad> quads, RenderPipeline pipeline, StagedVertexBuffer buffer,
                             Matrix4fc matrix) {
        if (quads.isEmpty() || pipeline == null || buffer == null) {
            return;
        }
        VertexFormat format = pipeline.getVertexFormatBinding(0);
        PrimitiveTopology topology = pipeline.getPrimitiveTopology();
        if (format == null || topology == null) {
            return;
        }
        boolean lines = topology == PrimitiveTopology.LINES
                || topology == PrimitiveTopology.DEBUG_LINES
                || topology == PrimitiveTopology.DEBUG_LINE_STRIP;

        VertexSorting sorting = topology == PrimitiveTopology.QUADS
                ? RenderSystem.getProjectionType().vertexSorting() : null;

        StagedVertexBuffer.Draw draw = buffer.appendDraw(format, topology, sorting);
        VertexConsumer builder = buffer.getVertexBuilder(draw);

        for (Quad quad : quads) {
            int color = quad.color;
            float alpha = ((color >>> 24) & 0xFF) / 255f;
            float red = ((color >>> 16) & 0xFF) / 255f;
            float green = ((color >>> 8) & 0xFF) / 255f;
            float blue = (color & 0xFF) / 255f;

            if (lines) {
                vertex(builder, matrix, quad.a, red, green, blue, alpha);
                vertex(builder, matrix, quad.b, red, green, blue, alpha);
                continue;
            }
            vertex(builder, matrix, quad.a, red, green, blue, alpha);
            vertex(builder, matrix, quad.b, red, green, blue, alpha);
            vertex(builder, matrix, quad.c, red, green, blue, alpha);
            vertex(builder, matrix, quad.d, red, green, blue, alpha);
            if (topology == PrimitiveTopology.TRIANGLES) {
                vertex(builder, matrix, quad.a, red, green, blue, alpha);
                vertex(builder, matrix, quad.c, red, green, blue, alpha);
                vertex(builder, matrix, quad.d, red, green, blue, alpha);
            }
        }

        buffer.upload();
        StagedVertexBuffer.ExecuteInfo info = buffer.getExecuteInfo(draw);
        if (info != null) {
            execute(pipeline, info);
        }
        buffer.endFrame();
    }

    private static void vertex(VertexConsumer builder, Matrix4fc matrix, Vec3 position,
                               float red, float green, float blue, float alpha) {
        builder.addVertex(matrix, (float) position.x, (float) position.y, (float) position.z)
                .setColor(red, green, blue, alpha);
    }

    private static void execute(RenderPipeline pipeline, StagedVertexBuffer.ExecuteInfo info) {
        Minecraft client = Minecraft.getInstance();
        RenderTarget target = client.gameRenderer.mainRenderTarget();
        GpuTextureView colorTexture = target.getColorTextureView();
        if (colorTexture == null) {
            return;
        }

        DynamicGpuData uniforms = RenderSystem.getDynamicUniforms();
        GpuBufferSlice dynamicTransforms = uniforms.writeTransform(
                RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try (RenderPass pass = encoder.createRenderPass(
                () -> "AuraLB world overlay",
                colorTexture,
                Optional.empty(),
                target.getDepthTextureView(),
                OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", dynamicTransforms);
            pass.setVertexBuffer(0, info.vertexBuffer().slice());
            pass.setIndexBuffer(info.indexBuffer(), info.indexType());
            pass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
        }
    }

    private record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
    }
}
