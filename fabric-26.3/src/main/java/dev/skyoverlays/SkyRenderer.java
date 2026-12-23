package dev.skyoverlays;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

/**
 * Draws a sky in two steps. The soft part goes into a smaller half-float image, which keeps the expensive
 * noise cheap. The composite step scales it up and adds stars, meteors and dither at full resolution.
 */
public final class SkyRenderer {
    private static final int PARAMS_SIZE = SkyConfig.PARAM_VECTORS * 16;
    private static final int PROJECTION_SIZE = 64;
    private static final int CUBE_VERTICES = 36;
    private static final int UNIFORM_COPY_DST = GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST;

    private static final RenderPipeline COMPOSITE = composite("composite")
        .withColorTargetState(new ColorTargetState(
            Optional.of(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR))
        .build();
    /** Writes rounded corners into the alpha channel. */
    private static final RenderPipeline PREVIEW_COMPOSITE = composite("preview")
        .withShaderDefine("PREVIEW", 1)
        .withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
        .build();
    private static final Map<SkyStyle, RenderPipeline> BASE = new EnumMap<>(SkyStyle.class);

    static {
        for (SkyStyle style : SkyStyle.values()) {
            BASE.put(style, pipeline("base_" + style.ordinal(), "sky/base")
                .withShaderDefine("STYLE", style.ordinal())
                .withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA16_FLOAT, ColorTargetState.WRITE_ALL))
                .build());
        }
    }

    private static final Surface WORLD = new Surface("world");
    private static final Map<SkyStyle, Preview> PREVIEWS = new EnumMap<>(SkyStyle.class);
    private static Preview backdrop;
    private static final int PLAYER_PICTURE = 1024;
    private static final Preview PLAYER = new Preview("player");
    private static final Preview HAND = new Preview("hand picture");

    private SkyRenderer() {
    }

    private static RenderPipeline.Builder composite(String name) {
        return pipeline(name, "sky/composite").withBindGroupLayout(BindGroupLayout.builder()
            .withUniform("BaseSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .build());
    }

    private static RenderPipeline.Builder pipeline(String name, String fragment) {
        return RenderPipeline.builder()
            .withLocation(SkyOverlays.id("pipeline/" + name))
            .withVertexShader(SkyOverlays.id("sky/view"))
            .withFragmentShader(SkyOverlays.id(fragment))
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .withBindGroupLayout(BindGroupLayout.builder()
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("SkyOverlay", UniformType.UNIFORM_BUFFER)
                .build());
    }

    /** Runs before Minecraft opens its sky pass, because passes cannot be nested. */
    public static void prepareWorld(RenderTarget screen) {
        SkyConfig config = SkyOverlays.config();
        int divisor = config.quality.divisor;
        SkyClock.advance(config);
        WORLD.drawBase(config.style, screen.width, screen.height, divisor, config.params(config.style, screen.width, screen.height, false, 0),
            RenderSystem.getProjectionMatrixBuffer(), RenderSystem.getModelViewMatrixCopy());
    }

    /** Draws the prepared sky into a pass that is already open. */
    public static void drawWorld(RenderPass pass) {
        WORLD.drawComposite(pass, COMPOSITE, RenderSystem.getProjectionMatrixBuffer(), RenderSystem.getModelViewMatrixCopy());
    }

    /** For dimensions where Minecraft opens no sky pass. */
    public static void drawWorldInOwnPass(RenderTarget screen) {
        prepareWorld(screen);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
            () -> "Sky overlay", screen.getColorTextureView(), Optional.empty())) {
            drawWorld(pass);
        }
    }

    public static GpuTextureView preview(SkyStyle style, int width, int height, int radius) {
        return PREVIEWS.computeIfAbsent(style, s -> new Preview("preview " + s.label)).draw(style, width, height, 2, radius);
    }

    public static GpuTextureView backdrop(SkyStyle style, int width, int height) {
        if (backdrop == null) {
            backdrop = new Preview("backdrop");
        }
        return backdrop.draw(style, width, height, 2, 0);
    }

    /** The sky that is painted on the player. */
    static TextureTarget playerPicture() {
        SkyConfig config = SkyOverlays.config();
        SkyClock.advance(config);
        PLAYER.draw(config.playerSky(), PLAYER_PICTURE, PLAYER_PICTURE, Math.max(config.quality.divisor, 2), config.playerParams(PLAYER_PICTURE));
        return PLAYER.image;
    }

    /** The sky that is painted on the first-person hand. */
    static TextureTarget handPicture() {
        SkyConfig config = SkyOverlays.config();
        SkyClock.advance(config);
        HAND.draw(config.handSky(), PLAYER_PICTURE, PLAYER_PICTURE, Math.max(config.quality.divisor, 2), config.handPictureParams(PLAYER_PICTURE));
        return HAND.image;
    }

    public static void closePreviews() {
        PREVIEWS.values().forEach(Preview::close);
        PREVIEWS.clear();
        if (backdrop != null) {
            backdrop.close();
            backdrop = null;
        }
    }

    public static void close() {
        closePreviews();
        PLAYER.close();
        HAND.close();
        HandPaint.close();
        WORLD.close();
    }

    static TextureTarget fit(TextureTarget target, String label, int width, int height, GpuFormat format) {
        if (target == null) {
            return new TextureTarget(label, width, height, format, null);
        }
        if (target.width != width || target.height != height) {
            target.resize(width, height);
        }
        return target;
    }

    /** One image of a sky: its settings and its low-resolution layer. */
    private static final class Surface {
        private final String name;
        private GpuBuffer params;
        private TextureTarget base;

        Surface(String name) {
            this.name = name;
        }

        void drawBase(SkyStyle style, int width, int height, int divisor, float[] values, GpuBufferSlice projection, Matrix4f view) {
            writeParams(values);
            base = fit(base, "Sky overlay " + name, Math.max(1, width / divisor), Math.max(1, height / divisor), GpuFormat.RGBA16_FLOAT);
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(view);
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Sky overlay base", base.getColorTextureView(), Optional.empty())) {
                draw(pass, BASE.get(style), projection, transforms);
            }
        }

        void drawComposite(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice projection, Matrix4f view) {
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(view);
            pass.pushDebugGroup(() -> "Sky overlay");
            draw(pass, pipeline, projection, transforms);
            pass.popDebugGroup();
        }

        private void draw(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice projection, GpuBufferSlice transforms) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
            pass.setUniform("Projection", projection);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform("SkyOverlay", params.slice());
            if (pipeline == COMPOSITE || pipeline == PREVIEW_COMPOSITE) {
                pass.setUniform("BaseSampler", base.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            }
            pass.draw(CUBE_VERTICES, 1, 0, 0);
        }

        private void writeParams(float[] values) {
            if (params == null) {
                params = RenderSystem.getDevice().createBuffer(() -> "Sky overlay settings " + name, UNIFORM_COPY_DST, PARAMS_SIZE);
            }
            try (MemoryStack stack = MemoryStack.stackPush()) {
                Std140Builder data = Std140Builder.onStack(stack, PARAMS_SIZE);
                for (int i = 0; i < values.length; i += 4) {
                    data.putVec4(values[i], values[i + 1], values[i + 2], values[i + 3]);
                }
                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(params.slice(), data.get());
            }
        }

        void close() {
            if (params != null) {
                params.close();
                params = null;
            }
            if (base != null) {
                base.destroyBuffers();
                base = null;
            }
        }
    }

    /** A sky seen from a fixed camera, for the settings screen. */
    private static final class Preview {
        private final Surface surface;
        private final String name;
        private GpuBuffer projection;
        private TextureTarget image;

        Preview(String name) {
            this.name = name;
            this.surface = new Surface(name);
        }

        GpuTextureView draw(SkyStyle style, int width, int height, int divisor, int radius) {
            SkyClock.advance(SkyOverlays.config());
            return draw(style, width, height, divisor, SkyOverlays.config().params(style, width, height, true, radius));
        }

        GpuTextureView draw(SkyStyle style, int width, int height, int divisor, float[] values) {
            image = fit(image, "Sky overlay " + name, width, height, GpuFormat.RGBA8_UNORM);
            if (projection == null) {
                projection = RenderSystem.getDevice().createBuffer(() -> "Sky overlay camera " + name, UNIFORM_COPY_DST, PROJECTION_SIZE);
            }
            try (MemoryStack stack = MemoryStack.stackPush()) {
                Matrix4f matrix = new Matrix4f().setPerspective((float) Math.toRadians(70.0), (float) width / height, 0.05F, 1000.0F);
                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(projection.slice(),
                    Std140Builder.onStack(stack, PROJECTION_SIZE).putMat4f(matrix).get());
            }
            Matrix4f view = new Matrix4f().rotateX(style.previewPitch).rotateY(style.previewYaw);
            surface.drawBase(style, width, height, divisor, values, projection.slice(), view);
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Sky overlay preview", image.getColorTextureView(), Optional.empty())) {
                surface.drawComposite(pass, PREVIEW_COMPOSITE, projection.slice(), view);
            }
            return image.getColorTextureView();
        }

        void close() {
            surface.close();
            if (projection != null) {
                projection.close();
                projection = null;
            }
            if (image != null) {
                image.destroyBuffers();
                image = null;
            }
        }
    }
}
