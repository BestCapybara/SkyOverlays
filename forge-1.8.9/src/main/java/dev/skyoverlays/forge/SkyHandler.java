package dev.skyoverlays.forge;

import dev.skyoverlays.SkyConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldProvider;
import net.minecraftforge.client.IRenderHandler;
import org.lwjgl.opengl.GL11;

/** Takes the place of Minecraft's sky, through the hooks Forge has for that. */
final class SkyHandler extends IRenderHandler {
    private static final ResourceLocation SUN = new ResourceLocation("textures/environment/sun.png");
    private static final ResourceLocation MOON = new ResourceLocation("textures/environment/moon_phases.png");

    private final IRenderHandler noClouds = new IRenderHandler() {
        @Override
        public void render(float partialTicks, WorldClient world, Minecraft mc) {
        }
    };
    /** What another mod had installed, to put back when the overlay is turned off. */
    private IRenderHandler otherSky;
    private IRenderHandler otherClouds;

    void attach(WorldClient world) {
        if (world == null) {
            return;
        }
        WorldProvider provider = world.provider;
        boolean active = SkyOverlaysForge.active(provider);
        if (active && provider.getSkyRenderer() != this) {
            otherSky = provider.getSkyRenderer();
            provider.setSkyRenderer(this);
        } else if (!active && provider.getSkyRenderer() == this) {
            provider.setSkyRenderer(otherSky);
        }
        boolean hide = active && !SkyOverlaysForge.config().clouds;
        if (hide && provider.getCloudRenderer() != noClouds) {
            otherClouds = provider.getCloudRenderer();
            provider.setCloudRenderer(noClouds);
        } else if (!hide && provider.getCloudRenderer() == noClouds) {
            provider.setCloudRenderer(otherClouds);
        }
    }

    @Override
    public void render(float partialTicks, WorldClient world, Minecraft mc) {
        SkyConfig config = SkyOverlaysForge.config();
        boolean seeThrough = config.opacity < 1.0F || config.blend == SkyConfig.Blend.GLOW;
        int dimension = world.provider.getDimensionId();
        GlStateManager.depthMask(false);
        if (seeThrough && dimension == 1) {
            world.provider.setSkyRenderer(null);
            mc.renderGlobal.renderSky(partialTicks, 2);
            world.provider.setSkyRenderer(this);
            GlStateManager.depthMask(false);
        } else if (seeThrough && world.provider.isSurfaceWorld()) {
            drawSkyColor(partialTicks, world, mc);
        }
        GlStateManager.disableFog();
        GlStateManager.disableAlpha();
        SkyRenderer.drawWorld(config.style);
        if (config.sunAndMoon && world.provider.isSurfaceWorld()) {
            drawSunAndMoon(partialTicks, world, mc);
        }
        // The state Minecraft's own sky leaves behind.
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableFog();
        GlStateManager.enableTexture2D();
        GlStateManager.depthMask(true);
    }

    /** The plain sky and sunrise, as Minecraft draws them. The screen already holds the fog color. */
    private static void drawSkyColor(float partialTicks, WorldClient world, Minecraft mc) {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        Vec3 sky = world.getSkyColor(mc.getRenderViewEntity(), partialTicks);
        GlStateManager.disableTexture2D();
        GlStateManager.enableFog();
        GlStateManager.color((float) sky.xCoord, (float) sky.yCoord, (float) sky.zCoord);
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        for (int x = -384; x <= 384; x += 64) {
            for (int z = -384; z <= 384; z += 64) {
                buffer.pos(x, 16.0, z).endVertex();
                buffer.pos(x + 64, 16.0, z).endVertex();
                buffer.pos(x + 64, 16.0, z + 64).endVertex();
                buffer.pos(x, 16.0, z + 64).endVertex();
            }
        }
        tessellator.draw();
        GlStateManager.disableFog();

        float[] glow = world.provider.calcSunriseSunsetColors(world.getCelestialAngle(partialTicks), partialTicks);
        if (glow != null) {
            GlStateManager.disableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            RenderHelper.disableStandardItemLighting();
            GlStateManager.shadeModel(GL11.GL_SMOOTH);
            GlStateManager.pushMatrix();
            GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(MathHelper.sin(world.getCelestialAngleRadians(partialTicks)) < 0.0F ? 180.0F : 0.0F, 0.0F, 0.0F, 1.0F);
            GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
            buffer.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
            buffer.pos(0.0, 100.0, 0.0).color(glow[0], glow[1], glow[2], glow[3]).endVertex();
            for (int i = 0; i <= 16; i++) {
                float angle = i * (float) Math.PI / 8.0F;
                float cos = MathHelper.cos(angle);
                buffer.pos(MathHelper.sin(angle) * 120.0F, cos * 120.0F, -cos * 40.0F * glow[3]).color(glow[0], glow[1], glow[2], 0.0F).endVertex();
            }
            tessellator.draw();
            GlStateManager.popMatrix();
            GlStateManager.shadeModel(GL11.GL_FLAT);
        }
        GlStateManager.enableTexture2D();
    }

    private static void drawSunAndMoon(float partialTicks, WorldClient world, Minecraft mc) {
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 1, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F - world.getRainStrength(partialTicks));
        GlStateManager.pushMatrix();
        GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(world.getCelestialAngle(partialTicks) * 360.0F, 1.0F, 0.0F, 0.0F);

        mc.getTextureManager().bindTexture(SUN);
        square(30.0, 100.0, 0.0, 0.0, 1.0, 1.0);
        int phase = world.getMoonPhase();
        double u = phase % 4 / 4.0;
        double v = phase / 4 % 2 / 2.0;
        mc.getTextureManager().bindTexture(MOON);
        square(20.0, -100.0, u + 0.25, v + 0.5, u, v);
        GlStateManager.popMatrix();
    }

    private static void square(double size, double y, double u0, double v0, double u1, double v1) {
        // The moon is seen from the other side, so its corners run the other way round.
        double z = y > 0.0 ? -size : size;
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(-size, y, z).tex(u0, v0).endVertex();
        buffer.pos(size, y, z).tex(u1, v0).endVertex();
        buffer.pos(size, y, -z).tex(u1, v1).endVertex();
        buffer.pos(-size, y, -z).tex(u0, v1).endVertex();
        tessellator.draw();
    }
}
