package dev.skyoverlays;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

/**
 * Paints the first-person hand and whatever it holds. Minecraft draws them as always; afterwards the depth they left
 * behind tells which pixels are theirs, so this works for every item.
 */
public final class HandPaint {
    private static final int SIZE = SkyConfig.HAND_VECTORS * 16;

    private static final RenderPipeline ROWS = pipeline("hand_rows", "hand/distance", "Source")
        .withShaderDefine("ROWS", 1)
        .withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA16_FLOAT, ColorTargetState.WRITE_ALL))
        .build();
    private static final RenderPipeline COLUMNS = pipeline("hand_columns", "hand/distance", "Source")
        .withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA16_FLOAT, ColorTargetState.WRITE_ALL))
        .build();
    private static final RenderPipeline PAINT = pipeline("hand_paint", "hand/paint", "Scene", "Hand", "HandDepth", "Field", "SkyPicture")
        .withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR))
        .build();

    private static GpuBuffer params;
    private static TextureTarget scene;
    private static TextureTarget hand;
    private static TextureTarget rows;
    private static TextureTarget field;
    private static boolean active;
    /** Where the hand is, in view space. Kept while a map is held, which has no single spot. */
    private static final Vector4f spot = new Vector4f(0.56F, -0.52F, -0.72F, 1.0F);
    private static boolean spotFound;

    private HandPaint() {
    }

    private static RenderPipeline.Builder pipeline(String name, String fragment, String... samplers) {
        BindGroupLayout.Builder layout = BindGroupLayout.builder().withUniform("HandPaint", UniformType.UNIFORM_BUFFER);
        for (String sampler : samplers) {
            layout.withUniform(sampler, UniformType.COMBINED_IMAGE_SAMPLER);
        }
        return RenderPipeline.builder()
            .withLocation(SkyOverlays.id("pipeline/" + name))
            .withVertexShader(SkyOverlays.id("hand/screen"))
            .withFragmentShader(SkyOverlays.id(fragment))
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .withBindGroupLayout(layout.build());
    }

    /** Right before the hand is drawn: remembers what is behind it. */
    public static void begin(RenderTarget screen) {
        active = SkyOverlays.config().handChams;
        spotFound = false;
        if (active) {
            scene = SkyRenderer.fit(scene, "Sky overlay behind the hand", screen.width, screen.height, GpuFormat.RGBA8_UNORM);
            copy(screen, scene);
        }
    }

    /** The main hand comes first; the other one follows its pattern. */
    public static void at(Matrix4fc pose) {
        if (active && !spotFound) {
            spotFound = true;
            spot.set(0.0F, 0.0F, 0.0F, 1.0F).mul(pose).mul(RenderSystem.getModelViewStack());
        }
    }

    /** Right after the hand was drawn. */
    public static void finish(RenderTarget screen, GpuTextureView depth, Matrix4f projection) {
        if (!active) {
            return;
        }
        active = false;
        SkyConfig config = SkyOverlays.config();
        int width = screen.width;
        int height = screen.height;
        TextureTarget picture = SkyRenderer.handPicture();
        hand = SkyRenderer.fit(hand, "Sky overlay hand", width, height, GpuFormat.RGBA8_UNORM);
        copy(screen, hand);
        int divisor = config.handDivisor(height);
        rows = SkyRenderer.fit(rows, "Sky overlay hand rows", Math.max(1, width / divisor), Math.max(1, height / divisor), GpuFormat.RGBA16_FLOAT);
        field = SkyRenderer.fit(field, "Sky overlay hand distance", rows.width, rows.height, GpuFormat.RGBA16_FLOAT);
        writeParams(config, width, height, projection);

        GpuSampler nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        GpuSampler linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        if (config.handHasLine()) {
            try (RenderPass pass = pass(rows.getColorTextureView(), ROWS)) {
                pass.setUniform("Source", depth, nearest);
                pass.draw(3, 1, 0, 0);
            }
            try (RenderPass pass = pass(field.getColorTextureView(), COLUMNS)) {
                pass.setUniform("Source", rows.getColorTextureView(), nearest);
                pass.draw(3, 1, 0, 0);
            }
        }
        try (RenderPass pass = pass(screen.getColorTextureView(), PAINT)) {
            pass.setUniform("Scene", scene.getColorTextureView(), nearest);
            pass.setUniform("Hand", hand.getColorTextureView(), nearest);
            pass.setUniform("HandDepth", depth, nearest);
            pass.setUniform("Field", field.getColorTextureView(), linear);
            pass.setUniform("SkyPicture", picture.getColorTextureView(), linear);
            pass.draw(3, 1, 0, 0);
        }
    }

    private static RenderPass pass(GpuTextureView target, RenderPipeline pipeline) {
        RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Sky overlay hand", target, Optional.empty());
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
        pass.setUniform("HandPaint", params.slice());
        return pass;
    }

    private static void copy(RenderTarget from, RenderTarget to) {
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(from.getColorTexture(), to.getColorTexture(), 0, 0, 0, 0, 0, from.width, from.height);
    }

    private static void writeParams(SkyConfig config, int width, int height, Matrix4f projection) {
        float x = width * 0.5F;
        float y = height * 0.5F;
        if (config.handPattern == SkyConfig.HandPattern.HAND) {
            Vector4f p = new Vector4f(spot).mul(projection);
            if (p.w > 0.0001F) {
                x *= p.x / p.w + 1.0F;
                y *= p.y / p.w + 1.0F;
            }
        } else if (config.handPattern == SkyConfig.HandPattern.WORLD) {
            var camera = Minecraft.getInstance().gameRenderer.mainCamera();
            float focal = projection.m11() * y;
            x -= (float) Math.toRadians(camera.yRot()) * focal;
            y += (float) Math.toRadians(camera.xRot()) * focal;
        }
        if (params == null) {
            params = RenderSystem.getDevice().createBuffer(() -> "Sky overlay hand settings", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SIZE);
        }
        float[] values = config.handParams(width, height, x, y);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder data = Std140Builder.onStack(stack, SIZE);
            for (int i = 0; i < values.length; i += 4) {
                data.putVec4(values[i], values[i + 1], values[i + 2], values[i + 3]);
            }
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(params.slice(), data.get());
        }
    }

    static void close() {
        for (TextureTarget target : new TextureTarget[]{scene, hand, rows, field}) {
            if (target != null) {
                target.destroyBuffers();
            }
        }
        scene = hand = rows = field = null;
        if (params != null) {
            params.close();
            params = null;
        }
    }
}
