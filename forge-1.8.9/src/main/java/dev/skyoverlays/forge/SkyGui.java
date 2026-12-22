package dev.skyoverlays.forge;

import dev.skyoverlays.SkyStyle;
import dev.skyoverlays.menu.Host;
import dev.skyoverlays.menu.SkyMenu;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/** Shows the shared menu. In a world the rest of the screen stays clear, so the real sky is the preview. */
public final class SkyGui extends GuiScreen implements Host {
    private static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");

    private static final class Image {
        final DynamicTexture texture;
        final int width;
        final int height;

        Image(int width, int height) {
            this.texture = new DynamicTexture(width, height);
            this.width = width;
            this.height = height;
        }
    }

    private final GuiScreen parent;
    private final SkyMenu menu = new SkyMenu(SkyOverlaysForge.config(), this);
    private final Map<String, Image> images = new HashMap<>();
    private int guiScale = 1;
    private boolean clipped;
    private long frame;

    public SkyGui(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        frame++;
        guiScale = new ScaledResolution(mc).getScaleFactor();
        if (mc.theWorld == null) {
            drawDefaultBackground();
            SkyRenderer.drawPicture(SkyOverlaysForge.config().style, 0, 0, mc.displayWidth, mc.displayHeight, -1, false);
        }
        GlStateManager.pushMatrix();
        GlStateManager.scale(1.0F / guiScale, 1.0F / guiScale, 1.0F);
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        menu.frame(Mouse.getX(), mc.displayHeight - Mouse.getY() - 1);
        GlStateManager.enableDepth();
        GlStateManager.enableAlpha();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }

    @Override
    public void handleMouseInput() throws IOException {
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            menu.scroll(wheel / 120.0);
        }
        if (Mouse.getEventButton() == 0) {
            if (Mouse.getEventButtonState()) {
                menu.mouseDown();
            } else {
                menu.mouseUp();
            }
        }
    }

    @Override
    protected void keyTyped(char typed, int code) throws IOException {
        if (code == Keyboard.KEY_ESCAPE) {
            if (!menu.escape()) {
                close();
            }
        } else if (isKeyComboCtrlV(code)) {
            menu.key(SkyMenu.Key.PASTE);
        } else {
            switch (code) {
                case Keyboard.KEY_BACK: menu.key(SkyMenu.Key.BACKSPACE); break;
                case Keyboard.KEY_DELETE: menu.key(SkyMenu.Key.DELETE); break;
                case Keyboard.KEY_LEFT: menu.key(SkyMenu.Key.LEFT); break;
                case Keyboard.KEY_RIGHT: menu.key(SkyMenu.Key.RIGHT); break;
                case Keyboard.KEY_HOME: menu.key(SkyMenu.Key.HOME); break;
                case Keyboard.KEY_END: menu.key(SkyMenu.Key.END); break;
                case Keyboard.KEY_RETURN:
                case Keyboard.KEY_NUMPADENTER: menu.key(SkyMenu.Key.ENTER); break;
                default: menu.type(typed);
            }
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        SkyOverlaysForge.config().save();
        for (Image image : images.values()) {
            image.texture.deleteGlTexture();
        }
        images.clear();
        SkyRenderer.closePictures();
    }

    // Host

    @Override
    public int width() {
        return mc.displayWidth;
    }

    @Override
    public int height() {
        return mc.displayHeight;
    }

    @Override
    public int guiScale() {
        return guiScale;
    }

    @Override
    public void rect(int x, int y, int w, int h, int argb) {
        // Faint colors would be dropped by the alpha test.
        GlStateManager.disableAlpha();
        Gui.drawRect(x, y, x + w, y + h, argb);
    }

    @Override
    public void texture(String key, int w, int h, int[] argb) {
        Image image = images.get(key);
        if (image == null || image.width != w || image.height != h) {
            if (image != null) {
                image.texture.deleteGlTexture();
            }
            image = new Image(w, h);
            images.put(key, image);
        }
        System.arraycopy(argb, 0, image.texture.getTextureData(), 0, argb.length);
        image.texture.updateDynamicTexture();
    }

    @Override
    public void image(String key, int x, int y, int w, int h, int sx, int sy, int sw, int sh, int argb) {
        Image image = images.get(key);
        double u0 = (double) sx / image.width;
        double v0 = (double) sy / image.height;
        double u1 = (double) (sx + sw) / image.width;
        double v1 = (double) (sy + sh) / image.height;
        int a = argb >>> 24;
        int r = argb >> 16 & 255;
        int g = argb >> 8 & 255;
        int b = argb & 255;
        GlStateManager.disableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.bindTexture(image.texture.getGlTextureId());
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        buffer.pos(x, y + h, 0.0).tex(u0, v1).color(r, g, b, a).endVertex();
        buffer.pos(x + w, y + h, 0.0).tex(u1, v1).color(r, g, b, a).endVertex();
        buffer.pos(x + w, y, 0.0).tex(u1, v0).color(r, g, b, a).endVertex();
        buffer.pos(x, y, 0.0).tex(u0, v0).color(r, g, b, a).endVertex();
        tessellator.draw();
    }

    @Override
    public void sky(SkyStyle style, int x, int y, int w, int h, int radius) {
        if (SkyRenderer.ready(style, frame)) {
            SkyRenderer.drawPicture(style, x, mc.displayHeight - y - h, w, h, radius, clipped);
            GlStateManager.disableDepth();
        }
    }

    @Override
    public void clip(int x, int y, int w, int h) {
        clipped = true;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x, mc.displayHeight - y - h, w, Math.max(h, 0));
    }

    @Override
    public void unclip() {
        clipped = false;
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    @Override
    public void minecraftText(String text, int x, int y, int scale, int argb) {
        GlStateManager.enableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        fontRendererObj.drawStringWithShadow(text, 0.0F, 0.0F, argb);
        GlStateManager.popMatrix();
    }

    @Override
    public int minecraftTextWidth(String text) {
        return fontRendererObj.getStringWidth(text);
    }

    @Override
    public void minecraftButton(int x, int y, int w, int h, int scale, boolean enabled, boolean hovered) {
        int v = 46 + (enabled ? hovered ? 40 : 20 : 0);
        int left = w / 2;
        int top = h / 2;
        mc.getTextureManager().bindTexture(WIDGETS);
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        drawTexturedModalRect(0, 0, 0, v, left, top);
        drawTexturedModalRect(left, 0, 200 - (w - left), v, w - left, top);
        drawTexturedModalRect(0, top, 0, v + 20 - (h - top), left, h - top);
        drawTexturedModalRect(left, top, 200 - (w - left), v + 20 - (h - top), w - left, h - top);
        GlStateManager.popMatrix();
    }

    @Override
    public void clickSound() {
        mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
    }

    @Override
    public String clipboard() {
        return getClipboardString();
    }

    @Override
    public boolean hasVanillaStars() {
        return false;
    }

    @Override
    public void close() {
        mc.displayGuiScreen(parent);
    }
}
