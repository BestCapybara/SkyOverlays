package dev.skyoverlays.forge;

import dev.skyoverlays.SkyClock;
import dev.skyoverlays.SkyConfig;
import dev.skyoverlays.SkyStyle;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.apache.commons.io.IOUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;
import org.lwjgl.util.glu.Project;

/**
 * Draws a sky in two steps. The soft part goes into a smaller half-float image, which keeps the expensive
 * noise cheap. The composite step scales it up and adds stars, meteors and dither at full resolution.
 */
final class SkyRenderer {
    private static final String[] UNIFORMS = {"Timing", "Look", "Target", "Haze", "Edge", "ColorDeep", "ColorMid", "ColorLight", "ColorAccent"};
    private static final Map<SkyStyle, Program> BASE = new EnumMap<>(SkyStyle.class);

    private static final Layer WORLD = new Layer();
    private static final Layer PREVIEW = new Layer();
    private static final Layer BACKDROP = new Layer();

    private static Program composite;
    private static Boolean supported;
    private static java.lang.reflect.Field shaderPack;
    private static long compiledFrame;

    private SkyRenderer() {
    }

    /** False on very old graphics cards, after a shader failed, and while an OptiFine shader pack draws its own sky. */
    static boolean supported() {
        if (supported == null) {
            supported = OpenGlHelper.framebufferSupported && GLContext.getCapabilities().OpenGL21;
            if (!supported) {
                SkyOverlaysForge.LOGGER.error("This graphics card does not support OpenGL 2.1, so no sky overlay is drawn");
            }
            for (String name : new String[]{"net.optifine.shaders.Shaders", "shadersmod.client.Shaders"}) {
                try {
                    shaderPack = Class.forName(name).getField("shaderPackLoaded");
                    break;
                } catch (ReflectiveOperationException | LinkageError e) {
                    // No OptiFine, or a version that keeps it elsewhere.
                }
            }
        }
        try {
            return supported && (shaderPack == null || !shaderPack.getBoolean(null));
        } catch (IllegalAccessException e) {
            shaderPack = null;
            return supported;
        }
    }

    /** Uses the camera Minecraft has set up. */
    static void drawWorld(SkyStyle style) {
        Minecraft mc = Minecraft.getMinecraft();
        draw(WORLD, style, 0, 0, mc.displayWidth, mc.displayHeight, SkyOverlaysForge.config().quality.divisor, false, 0, false);
    }

    /** A sky from a fixed camera, straight onto the screen. The position counts from the bottom left. */
    static void drawPicture(SkyStyle style, int x, int y, int w, int h, int radius, boolean clipped) {
        if (!supported()) {
            return;
        }
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        Project.gluPerspective(70.0F, (float) w / h, 0.05F, 1000.0F);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.rotate((float) Math.toDegrees(style.previewPitch), 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate((float) Math.toDegrees(style.previewYaw), 0.0F, 1.0F, 0.0F);
        draw(radius < 0 ? BACKDROP : PREVIEW, style, x, y, w, h, 2, true, Math.max(radius, 0), clipped);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
    }

    /** Compiling takes a moment, so a page of new pictures is spread over several frames. */
    static boolean ready(SkyStyle style, long frame) {
        if (BASE.containsKey(style)) {
            return true;
        }
        if (compiledFrame == frame) {
            return false;
        }
        compiledFrame = frame;
        return true;
    }

    private static void draw(Layer layer, SkyStyle style, int x, int y, int w, int h, int divisor, boolean preview, int radius, boolean clipped) {
        Program base = BASE.get(style);
        if (base == null) {
            base = new Program("#define STYLE " + style.ordinal() + "\n", "skies.glsl", "base.fsh");
            BASE.put(style, base);
        }
        if (composite == null) {
            composite = new Program("", "night.glsl", "composite.fsh");
        }
        if (!supported) {
            return;
        }
        SkyConfig config = SkyOverlaysForge.config();
        SkyClock.advance(config.speed);
        float[] params = config.params(style, w, h, preview, radius);
        params[17] = x;
        params[18] = y;

        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.disableCull();
        GlStateManager.disableDepth();
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        if (clipped) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
        int lowW = Math.max(w / divisor, 1);
        int lowH = Math.max(h / divisor, 1);
        layer.bind(lowW, lowH);
        GlStateManager.viewport(0, 0, lowW, lowH);
        base.use(params);
        cube();

        if (OpenGlHelper.isFramebufferEnabled()) {
            mc.getFramebuffer().bindFramebuffer(false);
        } else {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, 0);
        }
        GlStateManager.viewport(x, y, w, h);
        if (clipped) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
        }
        GlStateManager.enableBlend();
        // Colors are already multiplied by their opacity. The screen's own alpha is left alone.
        GlStateManager.tryBlendFuncSeparate(1, 771, 0, 1);
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(layer.texture);
        composite.use(params);
        cube();
        OpenGlHelper.glUseProgram(0);
        GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
        GlStateManager.enableCull();
    }

    private static void cube() {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        for (int side = -1; side <= 1; side += 2) {
            for (int axis = 0; axis < 3; axis++) {
                for (int corner = 0; corner < 4; corner++) {
                    int u = corner == 1 || corner == 2 ? 1 : -1;
                    int v = corner >= 2 ? 1 : -1;
                    buffer.pos(axis == 0 ? side : u, axis == 1 ? side : axis == 0 ? u : v, axis == 2 ? side : v).endVertex();
                }
            }
        }
        tessellator.draw();
    }

    static void closePictures() {
        PREVIEW.close();
        BACKDROP.close();
    }

    private static final class Program {
        private final int[] locations = new int[UNIFORMS.length];
        private int id;

        /** On an error the overlay turns itself off, so Minecraft keeps running with its own sky. */
        Program(String define, String... parts) {
            try {
                StringBuilder fragment = new StringBuilder("#version 120\n").append(define);
                for (String common : new String[]{"params.glsl", "hash.glsl", "noise.glsl", parts[0], parts[1]}) {
                    fragment.append(read(common)).append('\n');
                }
                int vertexShader = compile(GL20.GL_VERTEX_SHADER, read("view.vsh"));
                int fragmentShader = compile(GL20.GL_FRAGMENT_SHADER, fragment.toString());
                id = GL20.glCreateProgram();
                GL20.glAttachShader(id, vertexShader);
                GL20.glAttachShader(id, fragmentShader);
                GL20.glLinkProgram(id);
                GL20.glDeleteShader(vertexShader);
                GL20.glDeleteShader(fragmentShader);
                if (GL20.glGetProgrami(id, GL20.GL_LINK_STATUS) == 0) {
                    throw new IOException(GL20.glGetProgramInfoLog(id, 4096));
                }
                for (int i = 0; i < UNIFORMS.length; i++) {
                    locations[i] = GL20.glGetUniformLocation(id, UNIFORMS[i]);
                }
            } catch (IOException e) {
                SkyOverlaysForge.LOGGER.error("A sky shader does not work on this computer, turning the overlay off", e);
                supported = false;
            }
        }

        private static String read(String name) throws IOException {
            try (InputStream in = SkyRenderer.class.getResourceAsStream("/assets/skyoverlays/shaders/" + name)) {
                if (in == null) {
                    throw new IOException("Missing shader " + name);
                }
                return IOUtils.toString(in, StandardCharsets.UTF_8);
            }
        }

        private static int compile(int type, String source) throws IOException {
            int shader = GL20.glCreateShader(type);
            GL20.glShaderSource(shader, source);
            GL20.glCompileShader(shader);
            if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
                throw new IOException(GL20.glGetShaderInfoLog(shader, 4096));
            }
            return shader;
        }

        /** The sampler needs no value: it reads texture unit 0 by default. */
        void use(float[] params) {
            OpenGlHelper.glUseProgram(id);
            for (int i = 0; i < locations.length; i++) {
                if (locations[i] >= 0) {
                    GL20.glUniform4f(locations[i], params[i * 4], params[i * 4 + 1], params[i * 4 + 2], params[i * 4 + 3]);
                }
            }
        }
    }

    /** A small off-screen image, half-float where possible so that bright spots are not cut off. */
    private static final class Layer {
        private int framebuffer = -1;
        private int texture = -1;
        private int width;
        private int height;

        void bind(int w, int h) {
            if (framebuffer < 0 || width != w || height != h) {
                close();
                width = w;
                height = h;
                texture = GL11.glGenTextures();
                framebuffer = OpenGlHelper.glGenFramebuffers();
                allocate(GL30.GL_RGBA16F, GL11.GL_FLOAT);
                if (OpenGlHelper.glCheckFramebufferStatus(OpenGlHelper.GL_FRAMEBUFFER) != OpenGlHelper.GL_FRAMEBUFFER_COMPLETE) {
                    allocate(GL11.GL_RGBA8, GL11.GL_UNSIGNED_BYTE);
                }
            }
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebuffer);
        }

        private void allocate(int format, int type) {
            GlStateManager.bindTexture(texture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, format, width, height, 0, GL11.GL_RGBA, type, (ByteBuffer) null);
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebuffer);
            OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
        }

        void close() {
            if (framebuffer >= 0) {
                OpenGlHelper.glDeleteFramebuffers(framebuffer);
                GlStateManager.deleteTexture(texture);
                framebuffer = -1;
                texture = -1;
            }
        }
    }
}
