package dev.skyoverlays;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.skyoverlays.menu.Host;
import dev.skyoverlays.menu.SkyMenu;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/** Shows the shared menu. In a world the rest of the screen stays clear, so the real sky is the preview. */
public final class SkyScreen extends Screen implements Host {
    private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier BUTTON_HOVERED = Identifier.withDefaultNamespace("widget/button_highlighted");
    private static final Identifier BUTTON_DISABLED = Identifier.withDefaultNamespace("widget/button_disabled");

    private record Image(Identifier id, DynamicTexture texture, int width, int height) {
    }

    private final @Nullable Screen parent;
    private final SkyMenu menu = new SkyMenu(SkyOverlays.config(), this);
    private final Map<String, Image> images = new HashMap<>();
    private GuiGraphicsExtractor graphics;
    private boolean typing;

    public SkyScreen(@Nullable Screen parent) {
        super(Component.literal("Sky Overlays"));
        this.parent = parent;
    }

    private Window window() {
        return minecraft.getWindow();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level == null) {
            view(graphics, SkyRenderer.backdrop(SkyOverlays.config().style, window().getWidth(), window().getHeight()), 0, 0, width, height);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.graphics = graphics;
        graphics.pose().pushMatrix();
        graphics.pose().scale(1.0F / window().getGuiScale());
        menu.frame(minecraft.mouseHandler.xpos() * window().getWidth() / window().getScreenWidth(),
            minecraft.mouseHandler.ypos() * window().getHeight() / window().getScreenHeight());
        graphics.pose().popMatrix();
        this.graphics = null;
        setTyping(menu.typing());
    }

    /** Minecraft only delivers characters while something asks for text. */
    private void setTyping(boolean now) {
        if (typing != now) {
            typing = now;
            minecraft.onTextInputFocusChange(this, now);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            menu.mouseDown();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            menu.mouseUp();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        menu.scroll(scrollY);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        for (char c : event.codepointAsString().toCharArray()) {
            menu.type(c);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            return menu.escape() || super.keyPressed(event);
        }
        SkyMenu.Key key = event.isPaste() ? SkyMenu.Key.PASTE : switch (event.key()) {
            case InputConstants.KEY_BACKSPACE -> SkyMenu.Key.BACKSPACE;
            case InputConstants.KEY_DELETE -> SkyMenu.Key.DELETE;
            case InputConstants.KEY_LEFT -> SkyMenu.Key.LEFT;
            case InputConstants.KEY_RIGHT -> SkyMenu.Key.RIGHT;
            case InputConstants.KEY_HOME -> SkyMenu.Key.HOME;
            case InputConstants.KEY_END -> SkyMenu.Key.END;
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> SkyMenu.Key.ENTER;
            default -> null;
        };
        if (key != null) {
            menu.key(key);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed() {
        setTyping(false);
        SkyOverlays.config().save();
        images.values().forEach(image -> minecraft.getTextureManager().release(image.id));
        images.clear();
        SkyRenderer.closePreviews();
    }

    // Host

    @Override
    public int width() {
        return window().getWidth();
    }

    @Override
    public int height() {
        return window().getHeight();
    }

    @Override
    public int guiScale() {
        return window().getGuiScale();
    }

    @Override
    public void rect(int x, int y, int w, int h, int argb) {
        graphics.fill(x, y, x + w, y + h, argb);
    }

    @Override
    public void texture(String key, int w, int h, int[] argb) {
        Image old = images.get(key);
        boolean reuse = old != null && old.width == w && old.height == h;
        NativeImage pixels = reuse ? old.texture.getPixels() : new NativeImage(w, h, false);
        for (int i = 0; i < argb.length; i++) {
            pixels.setPixel(i % w, i / w, argb[i]);
        }
        if (reuse) {
            old.texture.upload();
            return;
        }
        Identifier id = SkyOverlays.id("menu/" + key.toLowerCase(Locale.ROOT));
        DynamicTexture texture = new DynamicTexture(() -> "Sky overlay " + key, pixels);
        minecraft.getTextureManager().register(id, texture);
        images.put(key, new Image(id, texture, w, h));
    }

    @Override
    public void image(String key, int x, int y, int w, int h, int sx, int sy, int sw, int sh, int argb) {
        Image image = images.get(key);
        graphics.blit(RenderPipelines.GUI_TEXTURED, image.id, x, y, sx, sy, w, h, sw, sh, image.width, image.height, argb);
    }

    @Override
    public void sky(SkyStyle style, int x, int y, int w, int h, int radius) {
        view(graphics, SkyRenderer.preview(style, w, h, radius), x, y, w, h);
    }

    private static void view(GuiGraphicsExtractor graphics, GpuTextureView view, int x, int y, int width, int height) {
        // Rendered images start at the bottom row.
        graphics.blit(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR), x, y, x + width, y + height, 0.0F, 1.0F, 1.0F, 0.0F);
    }

    @Override
    public void clip(int x, int y, int w, int h) {
        graphics.enableScissor(x, y, x + w, y + h);
    }

    @Override
    public void unclip() {
        graphics.disableScissor();
    }

    @Override
    public void minecraftText(String text, int x, int y, int scale, int argb) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y).scale(scale);
        graphics.text(font, text, 0, 0, argb);
        graphics.pose().popMatrix();
    }

    @Override
    public int minecraftTextWidth(String text) {
        return font.width(text);
    }

    @Override
    public void minecraftButton(int x, int y, int w, int h, int scale, boolean enabled, boolean hovered) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y).scale(scale);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, !enabled ? BUTTON_DISABLED : hovered ? BUTTON_HOVERED : BUTTON, 0, 0, w, h);
        graphics.pose().popMatrix();
    }

    @Override
    public void clickSound() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public String clipboard() {
        return minecraft.keyboardHandler.getClipboard();
    }

    @Override
    public boolean hasVanillaStars() {
        return true;
    }

    @Override
    public void close() {
        onClose();
    }
}
