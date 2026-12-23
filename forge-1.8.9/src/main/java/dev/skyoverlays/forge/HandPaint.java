package dev.skyoverlays.forge;

import dev.skyoverlays.SkyConfig;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

/**
 * Paints the first-person hand and whatever it holds. Minecraft draws them as always; afterwards the depth they left
 * behind tells which pixels are theirs, so this works for every item.
 */
public final class HandPaint {
    private static final String[] UNIFORMS = {"Screen", "Fill", "Line", "Extra", "LineA", "LineB", "Scan"};
    /** Texture units from here on. Minecraft uses 0 to 2. */
    private static final int FIRST_UNIT = 3;

    private final ScreenCopy scene = new ScreenCopy(GL11.GL_RGBA8, GL11.GL_RGBA);
    private final ScreenCopy hand = new ScreenCopy(GL11.GL_RGBA8, GL11.GL_RGBA);
    private final ScreenCopy depth = new ScreenCopy(GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT);
    private final SkyRenderer.Layer rows = new SkyRenderer.Layer();
    private final SkyRenderer.Layer field = new SkyRenderer.Layer();

    private boolean loaded;
    private boolean broken;
    /** OptiFine sends the event once more from inside renderHand. That one has to go through. */
    private boolean drawing;
    private Method renderHand, renderDirections;
    private Field handShown, equipped, equippedBefore;
    private int rowProgram, columnProgram, paintProgram;

    /** Last, so that other mods can still replace or hide the hand. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        SkyConfig config = SkyOverlaysForge.config();
        if (drawing || broken || !config.handChams || mc.gameSettings.thirdPersonView != 0 || mc.gameSettings.hideGUI || mc.thePlayer == null
            || mc.gameSettings.anaglyph || !SkyRenderer.supported()) {
            return;
        }
        load();
        if (broken) {
            return;
        }
        try {
            if (!handShown.getBoolean(mc.entityRenderer)) {
                return;
            }
            int texture = SkyRenderer.drawHandPicture();
            scene.take(mc.displayWidth, mc.displayHeight);
            // What Minecraft does after this event. Doing it here is the only way to get in right after the hand.
            event.setCanceled(true);
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
            drawing = true;
            try {
                renderHand.invoke(mc.entityRenderer, event.partialTicks, event.renderPass);
            } finally {
                drawing = false;
            }
            paint(mc, config, texture, event.partialTicks);
            renderDirections.invoke(mc.entityRenderer, event.partialTicks);
        } catch (ReflectiveOperationException e) {
            broken = true;
            SkyOverlaysForge.LOGGER.error("Could not draw the painted hand, turning that off", e);
        }
    }

    private void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            renderHand = ReflectionHelper.findMethod(EntityRenderer.class, null, new String[]{"renderHand", "func_78476_b"}, float.class, int.class);
            renderDirections = ReflectionHelper.findMethod(EntityRenderer.class, null, new String[]{"renderWorldDirections", "func_175067_i"}, float.class);
            handShown = ReflectionHelper.findField(EntityRenderer.class, "renderHand", "field_175074_C");
            equipped = ReflectionHelper.findField(ItemRenderer.class, "equippedProgress", "field_78454_c");
            equippedBefore = ReflectionHelper.findField(ItemRenderer.class, "prevEquippedProgress", "field_78451_d");
        } catch (RuntimeException e) {
            broken = true;
            SkyOverlaysForge.LOGGER.error("Could not find how the hand is drawn, so it is not painted", e);
            return;
        }
        rowProgram = SkyRenderer.link("screen.vsh", "hand_params.glsl", "paint.glsl", "hand.glsl", "hand_rows.fsh");
        columnProgram = SkyRenderer.link("screen.vsh", "hand_params.glsl", "paint.glsl", "hand.glsl", "hand_columns.fsh");
        paintProgram = SkyRenderer.link("screen.vsh", "hand_params.glsl", "paint.glsl", "hand.glsl", "hand_paint.fsh");
        broken = rowProgram < 0 || columnProgram < 0 || paintProgram < 0;
    }

    private void paint(Minecraft mc, SkyConfig config, int picture, float partialTicks) throws IllegalAccessException {
        int width = mc.displayWidth;
        int height = mc.displayHeight;
        hand.take(width, height);
        depth.take(width, height);
        float[] params = params(mc, config, width, height, partialTicks);
        int divisor = config.handDivisor(height);
        int lowW = Math.max(width / divisor, 1);
        int lowH = Math.max(height / divisor, 1);

        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        GlStateManager.disableCull();
        GlStateManager.disableDepth();
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        if (config.handHasLine()) {
            // Binding creates the images, which needs the normal texture unit.
            rows.bind(lowW, lowH);
            GlStateManager.viewport(0, 0, lowW, lowH);
            use(rowProgram, params, "Source");
            texture(0, depth.texture);
            fill();
            field.bind(lowW, lowH);
            use(columnProgram, params, "Source");
            texture(0, rows.texture);
            fill();
            SkyRenderer.bindScreen(mc);
            GlStateManager.viewport(0, 0, width, height);
        }
        use(paintProgram, params, "Scene", "Hand", "HandDepth", "Field", "SkyPicture");
        texture(0, scene.texture);
        texture(1, hand.texture);
        texture(2, depth.texture);
        texture(3, Math.max(field.texture, 0));
        texture(4, picture);
        fill();
        OpenGlHelper.glUseProgram(0);
        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
        GlStateManager.enableCull();
        if (blend) {
            GlStateManager.enableBlend();
        }
    }

    private float[] params(Minecraft mc, SkyConfig config, int width, int height, float partialTicks) throws IllegalAccessException {
        float x = width * 0.5F;
        float y = height * 0.5F;
        // The hand is always drawn with a field of view of 70 degrees.
        float focal = y / (float) Math.tan(Math.toRadians(35.0));
        EntityPlayerSP player = mc.thePlayer;
        if (config.handPattern == SkyConfig.HandPattern.HAND) {
            // Where ItemRenderer puts the item, and how walking moves it.
            ItemRenderer items = mc.getItemRenderer();
            float before = equippedBefore.getFloat(items);
            float lowered = 1.0F - (before + (equipped.getFloat(items) - before) * partialTicks);
            float swing = player.getSwingProgress(partialTicks);
            double root = Math.sqrt(swing) * Math.PI;
            double handX = 0.56 - 0.4 * Math.sin(root);
            double handY = -0.52 - 0.6 * lowered + 0.2 * Math.sin(root * 2.0);
            double handZ = -0.72 - 0.2 * Math.sin(swing * Math.PI);
            if (mc.gameSettings.viewBobbing) {
                float walked = -(player.distanceWalkedModified + (player.distanceWalkedModified - player.prevDistanceWalkedModified) * partialTicks);
                float amount = player.prevCameraYaw + (player.cameraYaw - player.prevCameraYaw) * partialTicks;
                handX += Math.sin(walked * Math.PI) * amount * 0.5;
                handY -= Math.abs(Math.cos(walked * Math.PI) * amount);
            }
            x += (float) (handX / -handZ) * focal;
            y += (float) (handY / -handZ) * focal;
        } else if (config.handPattern == SkyConfig.HandPattern.WORLD) {
            float yaw = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks;
            float pitch = player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks;
            x -= (float) Math.toRadians(yaw) * focal;
            y += (float) Math.toRadians(pitch) * focal;
        }
        return config.handParams(width, height, x, y);
    }

    private static void use(int program, float[] params, String... samplers) {
        OpenGlHelper.glUseProgram(program);
        for (int i = 0; i < UNIFORMS.length; i++) {
            GL20.glUniform4f(GL20.glGetUniformLocation(program, UNIFORMS[i]), params[i * 4], params[i * 4 + 1], params[i * 4 + 2], params[i * 4 + 3]);
        }
        for (int i = 0; i < samplers.length; i++) {
            GL20.glUniform1i(GL20.glGetUniformLocation(program, samplers[i]), FIRST_UNIT + i);
        }
    }

    private static void texture(int unit, int texture) {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + FIRST_UNIT + unit);
        GlStateManager.bindTexture(texture);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    private static void fill() {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        buffer.pos(-1.0, -1.0, 0.0).endVertex();
        buffer.pos(1.0, -1.0, 0.0).endVertex();
        buffer.pos(1.0, 1.0, 0.0).endVertex();
        buffer.pos(-1.0, 1.0, 0.0).endVertex();
        tessellator.draw();
    }

    /** A copy of the screen's color or depth. */
    private static final class ScreenCopy {
        private final int format, kind;
        private int texture = -1;
        private int width, height;

        ScreenCopy(int format, int kind) {
            this.format = format;
            this.kind = kind;
        }

        void take(int w, int h) {
            if (texture < 0) {
                texture = GL11.glGenTextures();
            }
            GlStateManager.bindTexture(texture);
            if (width != w || height != h) {
                width = w;
                height = h;
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, format, w, h, 0, kind, kind == GL11.GL_RGBA ? GL11.GL_UNSIGNED_BYTE : GL11.GL_FLOAT, (ByteBuffer) null);
            }
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
        }
    }
}
