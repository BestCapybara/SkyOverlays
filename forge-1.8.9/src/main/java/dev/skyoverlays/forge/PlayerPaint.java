package dev.skyoverlays.forge;

import dev.skyoverlays.SkyConfig;
import java.nio.FloatBuffer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.client.renderer.entity.layers.LayerCape;
import net.minecraft.client.renderer.entity.layers.LayerCustomHead;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector4f;

/**
 * Paints the player's own cape, armor and skin with a live picture of a sky. The game still draws them itself; a
 * shader is switched on around it.
 */
public final class PlayerPaint {
    /** Stands in for the cape of players who have none. */
    private static final ResourceLocation PLAIN_CAPE = new ResourceLocation("skyoverlays", "textures/cape.png");
    /** Free texture unit: Minecraft uses 0 to 2 for players. */
    private static final int PICTURE_UNIT = 3;

    private int program = -1;
    private boolean broken;
    private int paint, screen, outline, shift, hurt, body;
    private float chestX, chestY, blockSize;
    private final FloatBuffer buffer = BufferUtils.createFloatBuffer(16);
    private boolean painting;
    private boolean bodyPainted;
    /** Frames left in which the picture is still kept up to date. */
    private int wanted;

    private static SkyConfig config() {
        return SkyOverlaysForge.config();
    }

    private boolean active(Object entity) {
        return !broken && config().paintsPlayer() && entity == Minecraft.getMinecraft().thePlayer && SkyRenderer.playerTexture() >= 0;
    }

    /** The picture is drawn before the frame, while no other drawing can be disturbed. */
    @SubscribeEvent
    public void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || broken || !config().paintsPlayer() || !SkyRenderer.supported()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.thirdPersonView != 0 || mc.currentScreen != null) {
            wanted = 5;
        }
        if (mc.thePlayer != null && wanted > 0) {
            wanted--;
            SkyRenderer.drawPlayerPicture();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void beforePlayer(RenderPlayerEvent.Pre event) {
        if (event.entityPlayer != Minecraft.getMinecraft().thePlayer) {
            return;
        }
        wanted = 5;
        if (!active(event.entityPlayer)) {
            return;
        }
        wrapLayers(event.renderer);
        findBody(event);
        // The model comes right after this event, and the first layer right after the model.
        if (config().paintBody && !event.entityPlayer.isInvisible()) {
            bodyPainted = begin((EntityLivingBase) event.entityPlayer);
        }
    }

    /** Spectators have no layers, so the paint has to come off here as well. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void afterPlayer(RenderPlayerEvent.Post event) {
        end();
        bodyPainted = false;
    }

    /** Where the chest is on the screen, and how many pixels a block is there. */
    private void findBody(RenderPlayerEvent.Pre event) {
        Matrix4f view = matrix(GL11.GL_MODELVIEW_MATRIX);
        Matrix4f projection = matrix(GL11.GL_PROJECTION_MATRIX);
        Vector4f up = Matrix4f.transform(view, new Vector4f(0.0F, 1.0F, 0.0F, 0.0F), null);
        Vector4f chest = Matrix4f.transform(view, new Vector4f((float) event.x, (float) event.y + 0.94F, (float) event.z, 1.0F), null);
        Matrix4f.transform(projection, chest, chest);
        Minecraft mc = Minecraft.getMinecraft();
        chestX = (chest.x / chest.w + 1.0F) * 0.5F * mc.displayWidth;
        chestY = (chest.y / chest.w + 1.0F) * 0.5F * mc.displayHeight;
        blockSize = Math.max(Math.abs(projection.m11 / chest.w) * up.length() * 0.5F * mc.displayHeight, 0.01F);
    }

    private Matrix4f matrix(int name) {
        buffer.clear();
        GL11.glGetFloat(name, buffer);
        Matrix4f matrix = new Matrix4f();
        matrix.load(buffer);
        return matrix;
    }

    private void wrapLayers(RenderPlayer renderer) {
        List<LayerRenderer<EntityLivingBase>> layers = ReflectionHelper.getPrivateValue(RendererLivingEntity.class, renderer, "layerRenderers", "field_177097_h");
        if (!layers.isEmpty() && layers.get(0) instanceof AfterBody) {
            return;
        }
        for (int i = 0; i < layers.size(); i++) {
            LayerRenderer<EntityLivingBase> layer = layers.get(i);
            // By type and not by exact class, so that layers other mods have put in their place are painted too.
            Object raw = layer;
            if (raw instanceof LayerCape || raw.getClass().getSimpleName().contains("Cape")) {
                layers.set(i, new Painted(layer, SkyConfig.Part.CAPE));
            } else if (raw instanceof LayerArmorBase || raw instanceof LayerCustomHead) {
                layers.set(i, new Painted(layer, SkyConfig.Part.ARMOR));
            }
        }
        layers.add(0, new AfterBody(renderer));
    }

    private boolean begin(EntityLivingBase entity) {
        if (program < 0) {
            program = SkyRenderer.link("paint.vsh", "paint.glsl", "paint.fsh");
            if (program < 0) {
                broken = true;
                return false;
            }
            OpenGlHelper.glUseProgram(program);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "Own"), 0);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "Lightmap"), 1);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "SkyPicture"), PICTURE_UNIT);
            paint = GL20.glGetUniformLocation(program, "Paint");
            screen = GL20.glGetUniformLocation(program, "ScreenSize");
            outline = GL20.glGetUniformLocation(program, "Outline");
            shift = GL20.glGetUniformLocation(program, "Shift");
            body = GL20.glGetUniformLocation(program, "Body");
            hurt = GL20.glGetUniformLocation(program, "Hurt");
        }
        SkyConfig config = config();
        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + PICTURE_UNIT);
        GlStateManager.bindTexture(SkyRenderer.playerTexture());
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        OpenGlHelper.glUseProgram(program);
        GL20.glUniform4f(paint, config.playerDetail, config.playerScale, config.playerPattern == SkyConfig.Pattern.SCREEN ? 1.0F : 0.0F, config.playerGlow ? 1.0F : 0.0F);
        GL20.glUniform2f(screen, mc.displayWidth, mc.displayHeight);
        GL20.glUniform4f(outline, 0.0F, 0.0F, 0.0F, 0.0F);
        GL20.glUniform4f(shift, 0.0F, 0.0F, 0.0F, 0.0F);
        GL20.glUniform3f(body, chestX, chestY, blockSize);
        GL20.glUniform1f(hurt, entity.hurtTime > 0 || entity.deathTime > 0 ? 0.3F : 0.0F);
        painting = true;
        return true;
    }

    private void end() {
        if (painting) {
            painting = false;
            OpenGlHelper.glUseProgram(0);
        }
    }

    /** Draws the shape in one color, a little behind the model and moved to all sides, so only its edge shows. */
    private void outline(EntityLivingBase entity, float back, Runnable model) {
        Minecraft mc = Minecraft.getMinecraft();
        // Not in the inventory, where the player is small and has no world behind it.
        if (!config().playerOutline || !mc.getRenderManager().isRenderShadow() || !begin(entity)) {
            return;
        }
        int color = config().playerOutlineColor();
        GL20.glUniform4f(outline, (color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F, 1.0F);
        float width = Math.max(mc.displayHeight / 360.0F, 1.5F) * 2.0F;
        try {
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4.0;
                GL20.glUniform4f(shift, (float) Math.cos(angle) * width / mc.displayWidth, (float) Math.sin(angle) * width / mc.displayHeight, back, 0.0F);
                model.run();
            }
        } finally {
            end();
        }
    }

    /** The first layer: takes the paint off again after the body. */
    private final class AfterBody implements LayerRenderer<EntityLivingBase> {
        private final RenderPlayer renderer;

        AfterBody(RenderPlayer renderer) {
            this.renderer = renderer;
        }

        @Override
        public void doRenderLayer(EntityLivingBase entity, float swing, float amount, float partialTicks, float age, float yaw, float pitch, float scale) {
            if (!bodyPainted || entity != Minecraft.getMinecraft().thePlayer) {
                return;
            }
            end();
            bodyPainted = false;
            renderer.bindTexture(((AbstractClientPlayer) entity).getLocationSkin());
            outline(entity, 0.35F, () -> renderer.getMainModel().render(entity, swing, amount, age, yaw, pitch, scale));
        }

        @Override
        public boolean shouldCombineTextures() {
            return false;
        }
    }

    /** Another layer, with the paint on while it draws. */
    private final class Painted implements LayerRenderer<EntityLivingBase> {
        private final LayerRenderer<EntityLivingBase> layer;
        private final SkyConfig.Part part;

        Painted(LayerRenderer<EntityLivingBase> layer, SkyConfig.Part part) {
            this.layer = layer;
            this.part = part;
        }

        @Override
        public void doRenderLayer(EntityLivingBase entity, float swing, float amount, float partialTicks, float age, float yaw, float pitch, float scale) {
            Runnable draw = () -> layer.doRenderLayer(entity, swing, amount, partialTicks, age, yaw, pitch, scale);
            if (!active(entity) || !config().paints(part)) {
                draw.run();
                return;
            }
            NetworkPlayerInfo info = part == SkyConfig.Part.CAPE && ((AbstractClientPlayer) entity).getLocationCape() == null
                ? Minecraft.getMinecraft().getNetHandler().getPlayerInfo(entity.getUniqueID()) : null;
            if (info != null) {
                setCape(info, PLAIN_CAPE);
            }
            try {
                if (begin(entity)) {
                    draw.run();
                    end();
                    // The cape hangs close to the back, and its outline should not end up inside the body.
                    outline(entity, part == SkyConfig.Part.CAPE ? 0.06F : 0.35F, draw);
                } else {
                    draw.run();
                }
            } finally {
                end();
                if (info != null) {
                    setCape(info, null);
                }
            }
        }

        private void setCape(NetworkPlayerInfo info, ResourceLocation cape) {
            ReflectionHelper.setPrivateValue(NetworkPlayerInfo.class, info, cape, "locationCape", "field_178862_f");
        }

        @Override
        public boolean shouldCombineTextures() {
            return layer.shouldCombineTextures();
        }
    }
}
