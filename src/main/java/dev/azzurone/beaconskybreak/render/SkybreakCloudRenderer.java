package dev.azzurone.beaconskybreak.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Standalone translucent cloud-surface renderer. */
public final class SkybreakCloudRenderer {
    private static final int STRIDE = 7;
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("beacon_skybreak", "pipeline/clouds"))
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                    .withCull(false)
                    .build()
    );
    private static final StagedVertexBuffer BUFFER =
            new StagedVertexBuffer(() -> "Beacon Skybreak Cloud Mesh", RenderType.SMALL_BUFFER_SIZE);
    private static final Vector4f COLOR = new Vector4f(1.0f, 1.0f, 1.0f, 1.0f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static StagedVertexBuffer.Draw draw;

    private SkybreakCloudRenderer() {}

    public static void prepare(float[] vertices, Vec3 camera) {
        draw = null;
        if (vertices.length < STRIDE * 3) return;
        draw = BUFFER.appendDraw(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.TRIANGLES, null);
        Matrix4f cameraRelative = new Matrix4f().translation(
                (float) -camera.x, (float) -camera.y, (float) -camera.z);
        VertexConsumer consumer = BUFFER.getVertexBuilder(draw);
        for (int i = 0; i + STRIDE - 1 < vertices.length; i += STRIDE) {
            consumer.addVertex(cameraRelative, vertices[i], vertices[i + 1], vertices[i + 2])
                    .setColor(vertices[i + 3], vertices[i + 4], vertices[i + 5], vertices[i + 6]);
        }
        BUFFER.upload();
    }

    public static void render(RenderPass pass) {
        if (draw == null) return;
        StagedVertexBuffer.ExecuteInfo info = BUFFER.getExecuteInfo(draw);
        if (info == null) return;
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(
                RenderSystem.getModelViewMatrixCopy(), COLOR, MODEL_OFFSET, TEXTURE_MATRIX);
        pass.pushDebugGroup(() -> "Beacon Skybreak volumetric clouds");
        pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transforms);
        pass.setVertexBuffer(0, info.vertexBuffer().slice());
        pass.setIndexBuffer(info.indexBuffer(), info.indexType());
        pass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
        pass.popDebugGroup();
    }

    public static void endFrame() {
        BUFFER.endFrame();
        draw = null;
    }

    public static void close() {
        BUFFER.close();
        draw = null;
    }
}
