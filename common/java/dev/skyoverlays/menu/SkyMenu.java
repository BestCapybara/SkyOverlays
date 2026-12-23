package dev.skyoverlays.menu;

import dev.skyoverlays.SkyConfig;
import dev.skyoverlays.SkyStyle;
import dev.skyoverlays.Theme;
import dev.skyoverlays.Themes;
import java.awt.Color;
import java.awt.Font;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The whole menu, for both Minecraft versions and both looks. It is redrawn from the settings every frame, and each
 * control handles its own input while it is drawn. Sizes are in units; {@link #unit} pixels make one unit.
 */
public final class SkyMenu {
    public enum Key {
        BACKSPACE, DELETE, LEFT, RIGHT, HOME, END, ENTER, PASTE
    }

    private enum Tab {
        SKIES("Skies"), COLORS("Colors"), PLAYER("Player"), HAND("Hand"), OPTIONS("Options");

        final String label;

        Tab(String label) {
            this.label = label;
        }
    }

    private static final String[] SLOTS = {"Shadow", "Body", "Light", "Glow"};
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF9A9AA8;
    private static final int GOLD = 0xFFFFCC4D;
    private static final int SURFACE = 0x14FFFFFF;
    private static final int SURFACE_HOVER = 0x24FFFFFF;

    private static Font medium;
    private static Font semiBold;
    private static boolean fontsLoaded;

    private final SkyConfig config;
    private final Host host;
    private Tab tab;

    // Look and layout of the current frame
    private boolean modern;
    private float unit = 1.0F;
    private float panelX, panelY, panelW, panelH;
    private float pad, gap;
    private int accent = WHITE;
    private float frameTime;
    private long lastFrame;

    // Input
    private float mouseX, mouseY;
    private boolean down, pressed;
    private double wheel;
    private String dragging = "";
    /** Where the panel was grabbed, from its top left corner. */
    private float grabX, grabY;
    /** The size being chosen. It is used on release, or the slider would move away from the mouse. */
    private float newScale;
    private final Deque<Object> typed = new ArrayDeque<>();

    // Scrolling
    private final float[] scroll = new float[Tab.values().length];
    private final float[] scrollTarget = new float[Tab.values().length];
    private boolean clipped;
    private float clipY, clipH;

    // Text fields
    private String focus = "";
    private int caret;
    private final Map<String, String> texts = new HashMap<>();

    // Color picker
    private int slot = 2;
    private final float[] hsv = {0.7F, 0.5F, 1.0F};
    private int hsvColor = -1;
    private float squareHue = -1.0F;
    private int squareW, squareH;

    private final Map<String, Glyphs> glyphs = new HashMap<>();
    private final Map<String, Boolean> shapes = new HashMap<>();
    private final Map<String, Float> fades = new HashMap<>();

    public SkyMenu(SkyConfig config, Host host) {
        this.config = config;
        this.host = host;
        // Continue where the menu was closed.
        tab = Tab.values()[config.menuTab];
        for (int i = 0; i < scroll.length; i++) {
            scroll[i] = scrollTarget[i] = config.menuScroll[i];
        }
        if (!fontsLoaded) {
            fontsLoaded = true;
            medium = Glyphs.load("inter-medium.ttf");
            semiBold = Glyphs.load("inter-semibold.ttf");
        }
    }

    // ---------------------------------------------------------------- input

    public void mouseDown() {
        down = true;
        pressed = true;
    }

    public void mouseUp() {
        down = false;
    }

    public void scroll(double amount) {
        wheel += amount;
    }

    public void type(char c) {
        typed.add(c);
    }

    public void key(Key key) {
        typed.add(key);
    }

    /** Leaves a text field first; returns whether there was one. */
    public boolean escape() {
        boolean had = !focus.isEmpty();
        focus = "";
        return had;
    }

    public boolean typing() {
        return !focus.isEmpty();
    }

    // ---------------------------------------------------------------- frame

    public void frame(double pixelX, double pixelY) {
        long now = System.nanoTime();
        frameTime = lastFrame == 0L ? 0.0F : Math.min((now - lastFrame) / 1.0e9F, 0.1F);
        lastFrame = now;

        modern = !config.minecraftMenu && medium != null && semiBold != null;
        if (!down) {
            dragging = "";
            if (newScale > 0.0F) {
                config.menuScale = newScale;
                newScale = 0.0F;
            }
        }
        if (modern) {
            float fitted = Math.max(Math.min(host.width() / 1075.0F, host.height() / 675.0F), 0.6F);
            unit = Math.max(fitted * config.menuScale, 0.5F);
            pad = 16;
            gap = 8;
            panelW = 372;
            panelH = Math.min(480, host.height() / unit - 16);
        } else {
            // Minecraft's font and buttons only look right at whole sizes.
            int largest = Math.min(host.width() / 224, host.height() / 200);
            unit = Math.max(Math.min(Math.round(host.guiScale() * config.menuScale), largest), 1);
            pad = 6;
            gap = 2;
            panelW = 224;
            panelH = Math.min(240, host.height() / unit);
        }
        mouseX = (float) pixelX / unit;
        mouseY = (float) pixelY / unit;
        placePanel();
        accent = 0xFF000000 | readable(config.colors(config.style)[2]);
        boolean hadPress = pressed;
        String focusBefore = focus;

        if (modern) {
            shadow(panelX, panelY, panelW, panelH, 18, 26);
            box(panelX, panelY, panelW, panelH, 18, 0xEB111116);
            ring(panelX, panelY, panelW, panelH, 18, 0x1CFFFFFF);
        } else {
            host.rect(px(panelX), px(panelY), px(panelW), px(panelH), 0xC0101014);
            outline(panelX, panelY, panelW, panelH, 0x30FFFFFF);
        }
        float top = header();
        float bottom = footer();

        int index = tab.ordinal();
        float viewH = bottom - top;
        if (wheel != 0.0) {
            scrollTarget[index] -= (float) wheel * (modern ? 64 : 36);
            wheel = 0.0;
        }
        clip(top, viewH);
        float start = top - scroll[index];
        float end;
        switch (tab) {
            case SKIES: end = skies(start); break;
            case COLORS: end = colors(start); break;
            case PLAYER: end = player(start); break;
            case HAND: end = hand(start); break;
            default: end = options(start); break;
        }
        unclip();
        scrollBar(index, top, viewH, end - start);

        // A press that no control took clears the focused field.
        if (hadPress && pressed && focus.equals(focusBefore)) {
            focus = "";
        }
        // The free space around the title and tabs moves the panel.
        if (pressed && mouseY < top && inside(panelX, panelY, panelW, panelH)) {
            grabX = mouseX - panelX;
            grabY = mouseY - panelY;
            dragging = "panel";
        }
        pressed = false;
        typed.clear();
    }

    /** The position is kept as a share of the free space, so the panel stays on screen at any size. */
    private void placePanel() {
        float freeX = Math.max(host.width() / unit - panelW, 0.0F);
        float freeY = Math.max(host.height() / unit - panelH, 0.0F);
        if (dragging.equals("panel")) {
            if (freeX > 0.0F) {
                config.menuX = clamp((mouseX - grabX) / freeX, 0.0F, 1.0F);
            }
            if (freeY > 0.0F) {
                config.menuY = clamp((mouseY - grabY) / freeY, 0.0F, 1.0F);
            }
        }
        // Whole pixels, so nothing inside shifts against its neighbors while moving.
        panelX = px(freeX * config.menuX) / unit;
        panelY = px(freeY * config.menuY) / unit;
    }

    private void scrollBar(int index, float top, float viewH, float contentH) {
        float max = Math.max(contentH - viewH, 0.0F);
        if (max > 0.0F) {
            float w = modern ? 4 : 2;
            float x = panelX + panelW - (modern ? 9 : 4);
            float h = Math.max(viewH * viewH / contentH, 24);
            float y = top + (viewH - h) * clamp(scroll[index] / max, 0.0F, 1.0F);
            if (pressed && inside(x - 4, top, w + 8, viewH)) {
                pressed = false;
                dragging = "bar";
            }
            boolean held = dragging.equals("bar");
            if (held) {
                scrollTarget[index] = (mouseY - top - h / 2) / (viewH - h) * max;
            }
            box(x, y, w, h, w / 2, held || inside(x - 4, top, w + 8, viewH) ? 0x90FFFFFF : 0x40FFFFFF);
        }
        scrollTarget[index] = clamp(scrollTarget[index], 0.0F, max);
        // Searching shortens the list, so keep the place from before it.
        if (!searching()) {
            config.menuScroll[index] = scrollTarget[index];
        }
        float blend = modern ? 1.0F - (float) Math.exp(-frameTime * 18.0F) : 1.0F;
        scroll[index] += (scrollTarget[index] - scroll[index]) * blend;
        if (Math.abs(scrollTarget[index] - scroll[index]) < 0.3F) {
            scroll[index] = scrollTarget[index];
        }
    }

    /** Returns where the scrolling part begins. */
    private float header() {
        float x = panelX + pad;
        float w = panelW - pad * 2;
        if (!modern) {
            text("Sky Overlays", x + 1, panelY + 10, 0, true, WHITE);
            float each = (w - gap * (Tab.values().length - 1)) / Tab.values().length;
            for (Tab t : Tab.values()) {
                if (button(x + t.ordinal() * (each + gap), panelY + 18, each, 20, t.label, t != tab)) {
                    openTab(t);
                }
            }
            return !searchable() ? panelY + 42 : searchField(x, panelY + 42, w, 16) + 4;
        }

        text("Sky Overlays", x + 4, panelY + 31, 19, true, WHITE);
        float closeX = panelX + panelW - pad - 28;
        boolean over = inside(closeX, panelY + 17, 28, 28);
        box(closeX, panelY + 17, 28, 28, 14, over ? SURFACE_HOVER : SURFACE);
        cross(closeX + 14, panelY + 31, over ? WHITE : MUTED);
        if (click(closeX, panelY + 17, 28, 28)) {
            host.close();
        }
        if (toggle("enabled", closeX - 52, panelY + 20, config.enabled)) {
            config.enabled = !config.enabled;
        }

        float y = panelY + 60;
        box(x, y, w, 36, 11, SURFACE);
        float each = (w - 6) / Tab.values().length;
        float slide = fade("tab", tab.ordinal());
        box(x + 3 + slide * each, y + 3, each, 30, 9, accent);
        for (Tab t : Tab.values()) {
            float tx = x + 3 + t.ordinal() * each;
            int color = t == tab ? onAccent() : inside(tx, y, each, 36) ? WHITE : MUTED;
            centered(t.label, tx + each / 2, y + 18, 13, true, color);
            if (click(tx, y, each, 36)) {
                openTab(t);
            }
        }
        y += 36 + 10;
        return !searchable() ? y + 2 : searchField(x, y, w, 32) + 10;
    }

    private boolean searchable() {
        return tab == Tab.SKIES || tab == Tab.COLORS || tab == Tab.PLAYER && !config.playerMatchesSky || tab == Tab.HAND && !config.handMatchesSky;
    }

    private void openTab(Tab next) {
        tab = next;
        config.menuTab = next.ordinal();
        focus = "";
    }

    private float searchField(float x, float y, float w, float h) {
        String key = "search" + tab;
        String text = field(key, x, y, w, h, null, tab == Tab.SKIES ? "Search skies" : tab == Tab.COLORS ? "Search themes" : "Search skies and themes", 30);
        if (!text.isEmpty() && focus.equals(key)) {
            // Results change while typing, so start from the top.
            scrollTarget[tab.ordinal()] = Math.min(scrollTarget[tab.ordinal()], scroll[tab.ordinal()]);
        }
        return y + h;
    }

    private boolean searching() {
        String search = texts.get("search" + tab);
        return search != null && !search.trim().isEmpty();
    }

    private boolean matches(String label) {
        String search = texts.get("search" + tab);
        return search == null || label.toLowerCase(Locale.ROOT).contains(search.trim().toLowerCase(Locale.ROOT));
    }

    /** Returns where the scrolling part ends. */
    private float footer() {
        if (modern) {
            return panelY + panelH - 12;
        }
        float half = (panelW - pad * 2 - gap) / 2;
        float x = panelX + pad;
        float y = panelY + panelH - 23;
        if (button(x, y, half, 20, "Overlay: " + onOff(config.enabled), true)) {
            config.enabled = !config.enabled;
        }
        if (button(x + half + gap, y, half, 20, "Done", true)) {
            host.close();
        }
        return y - 3;
    }

    // ---------------------------------------------------------------- skies

    private float skies(float y) {
        float w = (panelW - pad * 2 - gap) / 2;
        float imageH = Math.round(w * 0.56F);
        float cellH = modern ? imageH + 25 : imageH;
        int shown = 0;
        for (SkyStyle style : skiesInOrder()) {
            if (!matches(style.label)) {
                continue;
            }
            float x = panelX + pad + shown % 2 * (w + gap);
            float cy = y + shown / 2 * (cellH + gap);
            shown++;
            if (!visible(cy, cellH)) {
                continue;
            }
            boolean chosen = sky() == style;
            boolean over = inside(x, cy, w, cellH);
            if (modern) {
                host.sky(style, px(x), px(cy), px(x + w) - px(x), px(cy + imageH) - px(cy), px(12));
                float glow = fade("sky" + style, chosen ? 1.0F : over ? 0.45F : 0.0F);
                if (glow > 0.01F) {
                    ring(x, cy, w, imageH, 12, alpha(chosen ? accent : WHITE, glow));
                    ring(x + 1, cy + 1, w - 2, imageH - 2, 11, alpha(chosen ? accent : WHITE, glow));
                }
                text(style.label, x + 3, cy + imageH + 12, 12.5F, chosen, chosen || over ? WHITE : MUTED);
            } else {
                host.sky(style, px(x), px(cy), px(w), px(imageH), 0);
                host.rect(px(x), px(cy + imageH - 12), px(w), px(12), 0x80000000);
                text(style.label, x + 4, cy + imageH - 6, 0, false, chosen ? WHITE : 0xFFD0D0D8);
                outline(x, cy, w, imageH, chosen ? WHITE : over ? 0xA0FFFFFF : 0x40FFFFFF);
            }
            boolean starred = config.starredSkies.contains(style.name());
            if (starred || over) {
                float size = modern ? 24 : 13;
                float inset = modern ? 3 : 2;
                float sx = x + w - inset - size;
                box(sx, cy + inset, size, size, size / 2, 0x90000000);
                star(config.starredSkies, style.name(), sx, cy + inset, size);
            }
            if (click(x, cy, w, cellH)) {
                if (tab == Tab.PLAYER) {
                    config.playerStyle = style;
                } else if (tab == Tab.HAND) {
                    config.handStyle = style;
                } else {
                    config.style = style;
                    config.enabled = true;
                }
            }
        }
        if (shown == 0 && tab != Tab.SKIES) {
            return y;
        }
        if (shown == 0) {
            centered("No sky with that name", panelX + panelW / 2, y + 30, 13, false, MUTED);
            return y + 60;
        }
        return y + (shown + 1) / 2 * (cellH + gap);
    }

    /** The sky that this tab chooses. */
    private SkyStyle sky() {
        return tab == Tab.PLAYER ? config.playerStyle : tab == Tab.HAND ? config.handStyle : config.style;
    }

    private List<SkyStyle> skiesInOrder() {
        List<SkyStyle> order = new ArrayList<>();
        for (boolean starred : new boolean[]{true, false}) {
            for (SkyStyle style : SkyStyle.values()) {
                if (config.starredSkies.contains(style.name()) == starred) {
                    order.add(style);
                }
            }
        }
        return order;
    }

    /** A star that adds something to a list of favorites, or takes it out. */
    private void star(List<String> starred, String id, float x, float y, float size) {
        boolean on = starred.contains(id);
        starShape(x + size / 2, y + size / 2, on, on ? GOLD : inside(x, y, size, size) ? WHITE : 0xFFB8B8C4);
        if (click(x, y, size, size) && !starred.remove(id)) {
            starred.add(id);
        }
    }

    // ---------------------------------------------------------------- colors

    private float colors(float y) {
        float x = panelX + pad;
        float w = panelW - pad * 2;
        boolean searching = searching();
        if (!searching) {
            if (config.palette.equals(SkyConfig.CUSTOM)) {
                y = editor(x, y, w);
            } else {
                if (button(x, y, w, modern ? 36 : 20, "Customize these colors", true)) {
                    config.customColors = config.colors(config.style);
                    SkyConfig.Preset preset = config.activePreset();
                    texts.put("name", preset == null ? "" : preset.name);
                    config.palette = SkyConfig.CUSTOM;
                }
                y += (modern ? 36 : 20) + gap;
            }
        }

        return themeLists(y, searching);
    }

    private float themeLists(float y, boolean searching) {
        List<Object> favorites = new ArrayList<>();
        List<Object> mine = new ArrayList<>();
        List<Object> others = new ArrayList<>();
        if (!searching) {
            mine.add(SkyConfig.MATCH_SKY);
            mine.add(SkyConfig.CUSTOM);
        }
        for (SkyConfig.Preset preset : config.presets) {
            (config.starredThemes.contains(SkyConfig.presetId(preset.name)) ? favorites : mine).add(preset);
        }
        for (Theme theme : Themes.ALL) {
            (config.starredThemes.contains(theme.id) ? favorites : others).add(theme);
        }
        y = themes("Starred", favorites, y);
        y = themes("Yours", mine, y);
        return themes("Themes", others, y);
    }

    private float themes(String title, List<Object> entries, float y) {
        List<Object> found = new ArrayList<>();
        for (Object entry : entries) {
            if (matches(themeLabel(entry))) {
                found.add(entry);
            }
        }
        if (found.isEmpty()) {
            return y;
        }
        y += modern ? 8 : 3;
        text(title, panelX + pad + 2, y + (modern ? 8 : 5), 12, true, MUTED);
        y += modern ? 24 : 12;

        float w = (panelW - pad * 2 - gap) / 2;
        float h = modern ? 40 : 18;
        for (int i = 0; i < found.size(); i++) {
            float cy = y + i / 2 * (h + gap);
            if (visible(cy, h)) {
                themeTile(found.get(i), panelX + pad + i % 2 * (w + gap), cy, w, h);
            }
        }
        return y + (found.size() + 1) / 2 * (h + gap);
    }

    private static String themeLabel(Object entry) {
        if (entry instanceof Theme) {
            return ((Theme) entry).label;
        }
        if (entry instanceof SkyConfig.Preset) {
            return ((SkyConfig.Preset) entry).name;
        }
        return entry.equals(SkyConfig.CUSTOM) ? "Custom" : "Match sky";
    }

    private void themeTile(Object entry, float x, float y, float w, float h) {
        SkyConfig.Preset preset = entry instanceof SkyConfig.Preset ? (SkyConfig.Preset) entry : null;
        String id = preset != null ? SkyConfig.presetId(preset.name) : entry instanceof Theme ? ((Theme) entry).id : (String) entry;
        int[] colors = preset != null ? preset.colors
            : entry instanceof Theme ? ((Theme) entry).colors()
            : entry.equals(SkyConfig.CUSTOM) ? config.customColors : Themes.get(sky().theme).colors();
        boolean chosen = (tab == Tab.PLAYER ? config.playerPalette : tab == Tab.HAND ? config.handPalette : config.palette).equals(id);
        boolean over = inside(x, y, w, h);

        float labelX;
        if (modern) {
            box(x, y, w, h, 11, over ? SURFACE_HOVER : SURFACE);
            if (chosen) {
                ring(x, y, w, h, 11, accent);
                ring(x + 1, y + 1, w - 2, h - 2, 10, accent);
            }
            for (int i = 3; i >= 0; i--) {
                box(x + 10 + i * 10, y + h / 2 - 9, 18, 18, 9, 0xFF1D1D24);
                box(x + 11 + i * 10, y + h / 2 - 8, 16, 16, 8, 0xFF000000 | colors[i]);
            }
            labelX = x + 66;
        } else {
            host.rect(px(x), px(y), px(w), px(h), 0x60000000);
            for (int i = 0; i < 4; i++) {
                host.rect(px(x + 3 + i * 7), px(y + 4), px(7), px(h - 8), 0xFF000000 | colors[i]);
            }
            outline(x, y, w, h, chosen ? WHITE : over ? 0xA0FFFFFF : 0x40FFFFFF);
            labelX = x + 35;
        }
        float right = x + w - (modern ? 8 : 3);
        if (preset != null) {
            float size = modern ? 20 : 12;
            right -= size;
            boolean overDelete = inside(right, y + h / 2 - size / 2, size, size);
            cross(right + size / 2, y + h / 2, overDelete ? 0xFFFF6B6B : MUTED);
            if (click(right, y + h / 2 - size / 2, size, size)) {
                // After this frame's lists were copied, so removing is safe here.
                config.deletePreset(preset);
                return;
            }
        }
        // "Match sky" and "Custom" are always near the top.
        if ((preset != null || entry instanceof Theme) && (over || config.starredThemes.contains(id))) {
            float size = modern ? 20 : 12;
            right -= size;
            star(config.starredThemes, id, right, y + h / 2 - size / 2, size);
        }
        text(fit(themeLabel(entry), right - labelX, 12.5F, chosen), labelX, y + h / 2, 12.5F, chosen, chosen || over ? WHITE : 0xFFC8C8D2);
        if (click(x, y, w, h)) {
            if (tab == Tab.PLAYER) {
                config.playerPalette = id;
            } else if (tab == Tab.HAND) {
                config.handPalette = id;
            } else {
                config.palette = id;
            }
        }
    }

    // ---------------------------------------------------------------- player

    private float player(float y) {
        boolean searching = searchable() && searching();
        if (!searching) {
            flowY = y;
            flowColumn = 0;
            section("Paint with a sky");
            option("Cape", config.paintCape, v -> config.paintCape = v);
            option("Armor", config.paintArmor, v -> config.paintArmor = v);
            option("Player model", config.paintBody, v -> config.paintBody = v);
            section("Look");
            option(modern ? "Match the sky overlay" : "Match sky", config.playerMatchesSky, v -> config.playerMatchesSky = v);
            choice("Pattern", SkyConfig.Pattern.values(), config.playerPattern, p -> p.label, v -> config.playerPattern = v);
            slider("Pattern size", 0.4F, 3.0F, config.playerScale, v -> config.playerScale = v, SkyMenu::times);
            slider("Texture detail", 0.0F, 1.0F, config.playerDetail, v -> config.playerDetail = v, SkyMenu::percent);
            option(modern ? "Glow in the dark" : "Glow", config.playerGlow, v -> config.playerGlow = v);
            option("Outline", config.playerOutline, v -> config.playerOutline = v);
            finishRow();
            y = flowY;
        }
        return config.playerMatchesSky ? y : ownLook(y, searching);
    }

    private float hand(float y) {
        boolean searching = searchable() && searching();
        if (!searching) {
            flowY = y;
            flowColumn = 0;
            section("First-person hand and item");
            option("Hand chams", config.handChams, v -> config.handChams = v);
            option(modern ? "Match the sky overlay" : "Match sky", config.handMatchesSky, v -> config.handMatchesSky = v);
            section("Fill");
            choice("Pattern", SkyConfig.HandPattern.values(), config.handPattern, p -> p.label, v -> config.handPattern = v);
            slider("Pattern size", 0.3F, 4.0F, config.handScale, v -> config.handScale = v, SkyMenu::times);
            slider("Swirl", 0.0F, 2.0F, config.handSwirl, v -> config.handSwirl = v, SkyMenu::percent);
            slider("Speed", 0.0F, 3.0F, config.handSpeed, v -> config.handSpeed = v, SkyMenu::times);
            slider("Brightness", 0.0F, 2.0F, config.handBrightness, v -> config.handBrightness = v, SkyMenu::percent);
            slider("Stars", 0.0F, 2.0F, config.handStars, v -> config.handStars = v, SkyMenu::percent);
            slider("Fill opacity", 0.0F, 1.0F, config.handFill, v -> config.handFill = v, SkyMenu::percent);
            slider(modern ? "Item detail" : "Detail", 0.0F, 1.0F, config.handDetail, v -> config.handDetail = v, SkyMenu::percent);
            section("Outline");
            choice("Color", SkyConfig.LineColor.values(), config.handLineColor, c -> c.label, v -> config.handLineColor = v);
            slider(modern ? "Outline opacity" : "Opacity", 0.0F, 1.0F, config.handLineOpacity, v -> config.handLineOpacity = v, SkyMenu::percent);
            slider("Thickness", 0.0F, 12.0F, config.handLineWidth, v -> config.handLineWidth = v, SkyMenu::pixels);
            slider("Softness", 0.0F, 4.0F, config.handLineSoftness, v -> config.handLineSoftness = v, SkyMenu::pixels);
            slider("Glow size", 0.0F, 40.0F, config.handGlowSize, v -> config.handGlowSize = v, SkyMenu::pixels);
            slider(modern ? "Glow strength" : "Glow", 0.0F, 1.5F, config.handGlow, v -> config.handGlow = v, SkyMenu::percent);
            slider("Inner glow", 0.0F, 1.5F, config.handRim, v -> config.handRim = v, SkyMenu::percent);
            slider("Color flow", 0.0F, 3.0F, config.handFlow, v -> config.handFlow = v, SkyMenu::times);
            finishRow();
            y = flowY;
        }
        return config.handMatchesSky ? y : ownLook(y, searching);
    }

    /** Every sky and theme, for something that does not match the sky overlay. */
    private float ownLook(float y, boolean searching) {
        if (!searching) {
            flowY = y;
            section("Sky");
            y = flowY + (modern ? 0 : 3);
        }
        y = skies(y);
        return themeLists(y, searching);
    }

    // ---------------------------------------------------------------- color picker

    private float editor(float x, float y, float w) {
        float inset = modern ? 12 : 4;
        float square = modern ? 132 : 70;
        float rowH = modern ? 32 : 16;
        float slotH = modern ? 46 : 26;
        float total = inset + slotH + inset + square + inset + rowH + gap + rowH + inset;
        if (modern) {
            box(x, y, w, total, 14, 0x10FFFFFF);
            ring(x, y, w, total, 14, 0x14FFFFFF);
        } else {
            host.rect(px(x), px(y), px(w), px(total), 0x60000000);
        }
        float left = x + inset;
        float inner = w - inset * 2;
        float cy = y + inset;

        // Which of the four colors is being edited
        float slotW = (inner - gap * 3) / 4;
        for (int i = 0; i < 4; i++) {
            float sx = left + i * (slotW + gap);
            boolean chosen = slot == i;
            boolean over = inside(sx, cy, slotW, slotH);
            float swatchH = slotH - (modern ? 18 : 12);
            if (modern) {
                box(sx, cy, slotW, swatchH, 9, 0xFF000000 | config.customColors[i]);
                ring(sx, cy, slotW, swatchH, 9, chosen ? WHITE : over ? 0x80FFFFFF : 0x30FFFFFF);
                if (chosen) {
                    ring(sx + 1, cy + 1, slotW - 2, swatchH - 2, 8, WHITE);
                }
            } else {
                host.rect(px(sx), px(cy), px(slotW), px(swatchH), 0xFF000000 | config.customColors[i]);
                outline(sx, cy, slotW, swatchH, chosen ? WHITE : 0x60FFFFFF);
            }
            centered(SLOTS[i], sx + slotW / 2, cy + slotH - (modern ? 6 : 5), 11.5F, chosen, chosen ? WHITE : MUTED);
            if (click(sx, cy, slotW, slotH)) {
                slot = i;
                focus = "";
            }
        }
        cy += slotH + inset;

        int current = config.customColors[slot];
        if (current != hsvColor) {
            float hue = hsv[0];
            Color.RGBtoHSB(current >> 16 & 255, current >> 8 & 255, current & 255, hsv);
            if (hsv[1] == 0.0F || hsv[2] == 0.0F) {
                // Gray has no hue; keep the strip where it was.
                hsv[0] = hue;
            }
            hsvColor = current;
        }
        float strip = modern ? 16 : 10;
        float squareWidth = inner - strip - inset;
        square(left, cy, squareWidth, square);
        hueStrip(left + squareWidth + inset, cy, strip, square);
        cy += square + inset;

        // Exact value
        float swatch = rowH;
        box(left, cy, swatch, rowH, modern ? 9 : 0, 0xFF000000 | config.customColors[slot]);
        String hexKey = "hex";
        String shown = String.format(Locale.ROOT, "#%06X", config.customColors[slot]);
        String hex = field(hexKey, left + swatch + gap, cy, inner - swatch - gap, rowH, shown, "#RRGGBB", 7);
        if (focus.equals(hexKey)) {
            String digits = hex.startsWith("#") ? hex.substring(1) : hex;
            if (digits.matches("[0-9a-fA-F]{6}")) {
                config.customColors[slot] = Integer.parseInt(digits, 16);
            }
        }
        cy += rowH + gap;

        // Save as a named preset
        float saveW = modern ? 84 : 50;
        String name = field("name", left, cy, inner - saveW - gap, rowH, null, "Name this preset", 24).trim();
        boolean enter = focus.equals("name") && typed.contains(Key.ENTER);
        if ((button(left + inner - saveW, cy, saveW, rowH, "Save", !name.isEmpty()) || enter) && !name.isEmpty()) {
            config.savePreset(name);
            config.save();
            texts.put("name", "");
            focus = "";
        }
        return y + total + gap;
    }

    private void square(float x, float y, float w, float h) {
        int pw = px(w);
        int ph = px(h);
        if (squareHue != hsv[0] || squareW != pw || squareH != ph) {
            squareHue = hsv[0];
            squareW = pw;
            squareH = ph;
            int pure = Color.HSBtoRGB(hsv[0], 1.0F, 1.0F);
            float radius = modern ? px(10) : 0;
            int[] pixels = new int[pw * ph];
            for (int row = 0; row < ph; row++) {
                float value = 1.0F - row / (float) Math.max(ph - 1, 1);
                for (int col = 0; col < pw; col++) {
                    int c = Theme.scale(Theme.mix(0xFFFFFF, pure, col / (float) Math.max(pw - 1, 1)), value);
                    pixels[row * pw + col] = coverage(col, row, pw, ph, radius) << 24 | c;
                }
            }
            host.texture("square", pw, ph, pixels);
        }
        host.image("square", px(x), px(y), pw, ph, 0, 0, pw, ph, WHITE);
        if (grab("square", x, y, w, h)) {
            hsv[1] = clamp((mouseX - x) / w, 0.0F, 1.0F);
            hsv[2] = 1.0F - clamp((mouseY - y) / h, 0.0F, 1.0F);
            applyHsv();
        }
        float size = modern ? 16 : 7;
        knob(x + hsv[1] * w - size / 2, y + (1.0F - hsv[2]) * h - size / 2, size, 0xFF000000 | config.customColors[slot]);
    }

    private void hueStrip(float x, float y, float w, float h) {
        int pw = px(w);
        int ph = px(h);
        String key = "hue" + pw + "x" + ph + modern;
        if (shapes.put(key, true) == null) {
            int[] pixels = new int[pw * ph];
            for (int row = 0; row < ph; row++) {
                int c = Color.HSBtoRGB(row / (float) ph, 1.0F, 1.0F) & 0xFFFFFF;
                for (int col = 0; col < pw; col++) {
                    pixels[row * pw + col] = coverage(col, row, pw, ph, modern ? pw / 2.0F : 0.0F) << 24 | c;
                }
            }
            host.texture(key, pw, ph, pixels);
        }
        host.image(key, px(x), px(y), pw, ph, 0, 0, pw, ph, WHITE);
        if (grab("hue", x, y, w, h)) {
            // Stop just short of the end, where red would jump back to the start.
            hsv[0] = clamp((mouseY - y) / h, 0.0F, 0.999F);
            applyHsv();
        }
        if (modern) {
            knob(x - 1, y + hsv[0] * h - 9, 18, 0xFF000000 | Color.HSBtoRGB(hsv[0], 1.0F, 1.0F));
        } else {
            outline(x - 1, y + hsv[0] * h - 1, w + 2, 3, WHITE);
        }
    }

    private void applyHsv() {
        hsvColor = Color.HSBtoRGB(hsv[0], hsv[1], hsv[2]) & 0xFFFFFF;
        config.customColors[slot] = hsvColor;
        focus = "";
    }

    private void knob(float x, float y, float size, int color) {
        if (modern) {
            box(x - 1, y - 1, size + 2, size + 2, size / 2 + 1, 0x50000000);
            box(x, y, size, size, size / 2, WHITE);
            box(x + 3, y + 3, size - 6, size - 6, size / 2 - 3, color);
        } else {
            host.rect(px(x), px(y), px(size), px(size), WHITE);
            host.rect(px(x + 1), px(y + 1), px(size - 2), px(size - 2), color);
        }
    }

    // ---------------------------------------------------------------- options

    /** Places controls one below the other, or in two columns in the Minecraft look. */
    private float flowY;
    private int flowColumn;

    private float options(float y) {
        flowY = y;
        flowColumn = 0;
        section("Sky");
        slider("Opacity", 0.05F, 1.0F, config.opacity, v -> config.opacity = v, SkyMenu::percent);
        slider("Brightness", 0.2F, 2.0F, config.brightness, v -> config.brightness = v, SkyMenu::percent);
        slider("Speed", 0.0F, 4.0F, config.speed, v -> config.speed = v, v -> v == 0.0F ? "Frozen" : times(v));
        slider("Detail", 0.4F, 3.0F, config.scale, v -> config.scale = v, SkyMenu::times);
        slider("Stars", 0.0F, 2.0F, config.stars, v -> config.stars = v, v -> v == 0.0F ? "Off" : percent(v));
        choice("Quality", SkyConfig.Quality.values(), config.quality, q -> q.label, v -> config.quality = v);
        choice("Blend", SkyConfig.Blend.values(), config.blend, b -> b.label, v -> config.blend = v);
        section("World");
        option("Tint fog", config.tintFog, v -> config.tintFog = v);
        option("Sun and moon", config.sunAndMoon, v -> config.sunAndMoon = v);
        if (host.hasVanillaStars()) {
            option("Vanilla stars", config.vanillaStars, v -> config.vanillaStars = v);
        }
        option("Clouds", config.clouds, v -> config.clouds = v);
        option("Overworld", config.overworld, v -> config.overworld = v);
        option("Nether", config.nether, v -> config.nether = v);
        option("The End", config.end, v -> config.end = v);
        section("Menu");
        slider("Menu size", 0.5F, 1.5F, newScale > 0.0F ? newScale : config.menuScale, v -> newScale = v, SkyMenu::percent);
        centerButton();
        option(modern ? "Minecraft style menu" : "MC style", config.minecraftMenu, v -> config.minecraftMenu = v);
        finishRow();
        return flowY;
    }

    private void centerButton() {
        float w = modern ? panelW - pad * 2 : (panelW - pad * 2 - gap) / 2;
        float h = modern ? 36 : 20;
        float x = panelX + pad + flowColumn * (w + gap);
        float y = flowY;
        advance(h);
        if (button(x, y, w, h, modern ? "Move menu to the center" : "Center menu", config.menuX != 0.5F || config.menuY != 0.5F)) {
            config.menuX = 0.5F;
            config.menuY = 0.5F;
        }
    }

    private void finishRow() {
        if (flowColumn == 1) {
            flowColumn = 0;
            flowY += 20 + gap;
        }
    }

    private void section(String title) {
        finishRow();
        if (modern) {
            text(title, panelX + pad + 2, flowY + 10, 12, true, MUTED);
            flowY += 26;
        }
    }

    private static String percent(float value) {
        return Math.round(value * 100.0F) + "%";
    }

    private static String pixels(float value) {
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    private static String times(float value) {
        return String.format(Locale.ROOT, "%.1fx", value);
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    private void slider(String name, float min, float max, float value, Consumer<Float> apply, Function<Float, String> format) {
        float w = modern ? panelW - pad * 2 : (panelW - pad * 2 - gap) / 2;
        float h = modern ? 48 : 20;
        float x = panelX + pad + flowColumn * (w + gap);
        float y = flowY;
        advance(h);
        if (!visible(y, h)) {
            return;
        }
        float trackX = modern ? x + 14 : x + 4;
        float trackW = modern ? w - 28 : w - 8;
        if (grab("slider" + name, x, y, w, h)) {
            float t = clamp((mouseX - trackX) / trackW, 0.0F, 1.0F);
            value = Math.round((min + (max - min) * t) * 20.0F) / 20.0F;
            apply.accept(value);
        }
        float t = clamp((value - min) / (max - min), 0.0F, 1.0F);
        boolean held = dragging.equals("slider" + name);
        if (modern) {
            box(x, y, w, h, 11, held || inside(x, y, w, h) ? 0x1CFFFFFF : SURFACE);
            text(name, x + 14, y + 16, 13, false, WHITE);
            String shown = format.apply(value);
            text(shown, x + w - 14 - textWidth(shown, 13, false), y + 16, 13, false, MUTED);
            box(trackX, y + 32, trackW, 4, 2, 0x30FFFFFF);
            if (t > 0.01F) {
                box(trackX, y + 32, Math.max(trackW * t, 4), 4, 2, accent);
            }
            float size = 12 + 3 * fade("knob" + name, held ? 1.0F : 0.0F);
            box(trackX + trackW * t - size / 2, y + 34 - size / 2, size, size, size / 2, WHITE);
        } else {
            host.minecraftButton(px(x), px(y), Math.round(w), 20, Math.round(unit), false, false);
            host.minecraftButton(px(x + (w - 8) * t), px(y), 8, 20, Math.round(unit), true, held || inside(x, y, w, h));
            centered(name + ": " + format.apply(value), x + w / 2, y + 10, 0, false, WHITE);
        }
    }

    private void option(String name, boolean value, Consumer<Boolean> apply) {
        if (!modern) {
            float w = (panelW - pad * 2 - gap) / 2;
            float x = panelX + pad + flowColumn * (w + gap);
            float y = flowY;
            advance(20);
            if (button(x, y, w, 20, name + ": " + onOff(value), true)) {
                apply.accept(!value);
            }
            return;
        }
        float x = panelX + pad;
        float w = panelW - pad * 2;
        float y = flowY;
        advance(38);
        if (!visible(y, 38)) {
            return;
        }
        box(x, y, w, 38, 11, inside(x, y, w, 38) ? 0x1CFFFFFF : SURFACE);
        text(name, x + 14, y + 19, 13, false, WHITE);
        toggle("option" + name, x + w - 14 - 38, y + 8, value);
        if (click(x, y, w, 38)) {
            apply.accept(!value);
        }
    }

    private <T> void choice(String name, T[] values, T value, Function<T, String> label, Consumer<T> apply) {
        int current = Arrays.asList(values).indexOf(value);
        if (!modern) {
            float w = (panelW - pad * 2 - gap) / 2;
            float x = panelX + pad + flowColumn * (w + gap);
            float y = flowY;
            advance(20);
            if (button(x, y, w, 20, name + ": " + label.apply(value), true)) {
                apply.accept(values[(current + 1) % values.length]);
            }
            return;
        }
        float x = panelX + pad;
        float w = panelW - pad * 2;
        float y = flowY;
        advance(42);
        if (!visible(y, 42)) {
            return;
        }
        box(x, y, w, 42, 11, SURFACE);
        text(name, x + 14, y + 21, 13, false, WHITE);
        float each = 56;
        float left = x + w - 7 - each * values.length;
        box(left, y + 7, each * values.length, 28, 9, 0x40000000);
        box(left + 2 + fade("choice" + name, current) * each, y + 9, each - 4, 24, 7, accent);
        for (int i = 0; i < values.length; i++) {
            float cx = left + i * each;
            centered(label.apply(values[i]), cx + each / 2, y + 21, 12, i == current,
                i == current ? onAccent() : inside(cx, y + 7, each, 28) ? WHITE : MUTED);
            if (click(cx, y + 7, each, 28)) {
                apply.accept(values[i]);
            }
        }
    }

    private void advance(float h) {
        if (modern) {
            flowY += h + 6;
        } else if (flowColumn == 0) {
            flowColumn = 1;
        } else {
            flowColumn = 0;
            flowY += h + gap;
        }
    }

    // ---------------------------------------------------------------- controls

    private boolean button(float x, float y, float w, float h, String label, boolean enabled) {
        if (!visible(y, h)) {
            return false;
        }
        boolean over = enabled && inside(x, y, w, h);
        if (modern) {
            box(x, y, w, h, 10, !enabled ? SURFACE : over ? alpha(accent, 1.0F) : alpha(accent, 0.86F));
            centered(label, x + w / 2, y + h / 2, 13, true, enabled ? onAccent() : 0xFF6A6A76);
        } else {
            host.minecraftButton(px(x), px(y), Math.round(w), Math.round(h), Math.round(unit), enabled, over);
            centered(label, x + w / 2, y + h / 2, 0, false, enabled ? WHITE : 0xFFA0A0A0);
        }
        return enabled && click(x, y, w, h);
    }

    /** 38 by 22. */
    private boolean toggle(String key, float x, float y, boolean value) {
        float t = fade(key, value ? 1.0F : 0.0F);
        box(x, y, 38, 22, 11, 0x30FFFFFF);
        if (t > 0.01F) {
            box(x, y, 38, 22, 11, alpha(accent, t));
        }
        box(x + 3 + 16 * t, y + 3, 16, 16, 8, WHITE);
        return key.equals("enabled") && click(x, y, 38, 22);
    }

    /** A text field. A given value is shown until the player focuses the field and edits it. */
    private String field(String key, float x, float y, float w, float h, String value, String hint, int limit) {
        boolean focused = focus.equals(key);
        if (value != null && !focused) {
            texts.put(key, value);
        }
        String text = texts.getOrDefault(key, "");
        if (visible(y, h) && click(x, y, w, h)) {
            focus = key;
            focused = true;
            caret = text.length();
        }
        if (focused) {
            caret = Math.min(caret, text.length());
            for (Object event : typed) {
                text = edit(text, event, limit);
            }
            texts.put(key, text);
        }
        if (!visible(y, h)) {
            return text;
        }
        if (modern) {
            box(x, y, w, h, 10, focused ? 0x50000000 : 0x38000000);
            ring(x, y, w, h, 10, focused ? accent : inside(x, y, w, h) ? 0x40FFFFFF : 0x20FFFFFF);
        } else {
            host.rect(px(x), px(y), px(w), px(h), 0xFF000000);
            outline(x, y, w, h, focused ? WHITE : 0xFFA0A0A0);
        }
        float left = x + (modern ? 12 : 4);
        float room = w - (modern ? 24 : 8);
        if (text.isEmpty() && !focused) {
            text(hint, left, y + h / 2, 13, false, 0xFF747482);
            return text;
        }
        // Show the part around the caret.
        int from = 0;
        while (focused && from < caret && textWidth(text.substring(from, caret), 13, false) > room) {
            from++;
        }
        String shown = text.substring(from);
        while (!shown.isEmpty() && textWidth(shown, 13, false) > room) {
            shown = shown.substring(0, shown.length() - 1);
        }
        text(shown, left, y + h / 2, 13, false, WHITE);
        if (focused && System.currentTimeMillis() / 500L % 2L == 0L) {
            float cx = left + textWidth(text.substring(from, caret), 13, false);
            float ch = modern ? 16 : 10;
            host.rect(px(cx), px(y + h / 2 - ch / 2), Math.max(px(1), 1), px(ch), modern ? accent : WHITE);
        }
        return text;
    }

    private String edit(String text, Object event, int limit) {
        if (event instanceof Character) {
            return insert(text, String.valueOf(event), limit);
        }
        switch ((Key) event) {
            case BACKSPACE:
                if (caret > 0) {
                    caret--;
                    return text.substring(0, caret) + text.substring(caret + 1);
                }
                break;
            case DELETE:
                if (caret < text.length()) {
                    return text.substring(0, caret) + text.substring(caret + 1);
                }
                break;
            case LEFT:
                caret = Math.max(caret - 1, 0);
                break;
            case RIGHT:
                caret = Math.min(caret + 1, text.length());
                break;
            case HOME:
                caret = 0;
                break;
            case END:
                caret = text.length();
                break;
            case PASTE:
                String pasted = host.clipboard();
                return pasted == null ? text : insert(text, pasted, limit);
            default:
                break;
        }
        return text;
    }

    private String insert(String text, String added, int limit) {
        StringBuilder clean = new StringBuilder();
        for (char c : added.toCharArray()) {
            if (c >= ' ' && c <= 255 && c != 127 && c != '\u00A7') {
                clean.append(c);
            }
        }
        String part = clean.substring(0, Math.max(0, Math.min(clean.length(), limit - text.length())));
        String result = text.substring(0, caret) + part + text.substring(caret);
        caret += part.length();
        return result;
    }

    // ---------------------------------------------------------------- input helpers

    private boolean inside(float x, float y, float w, float h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h
            && (!clipped || mouseY >= clipY && mouseY < clipY + clipH) && (dragging.isEmpty() || !down);
    }

    private boolean click(float x, float y, float w, float h) {
        if (pressed && inside(x, y, w, h)) {
            pressed = false;
            host.clickSound();
            return true;
        }
        return false;
    }

    /** True while the mouse is held after being pressed in this area. */
    private boolean grab(String key, float x, float y, float w, float h) {
        if (pressed && inside(x, y, w, h)) {
            pressed = false;
            dragging = key;
            return true;
        }
        return dragging.equals(key);
    }

    private void clip(float y, float h) {
        clipped = true;
        clipY = y;
        clipH = h;
        host.clip(px(panelX), px(y), px(panelW), px(h));
    }

    private void unclip() {
        clipped = false;
        host.unclip();
    }

    private boolean visible(float y, float h) {
        return !clipped || y + h > clipY && y < clipY + clipH;
    }

    // ---------------------------------------------------------------- drawing helpers

    private int px(float units) {
        return Math.round(units * unit);
    }

    /** Eases a value towards its target; each key keeps its own state. */
    private float fade(String key, float target) {
        Float old = fades.get(key);
        float value = old == null ? target : old + (target - old) * (1.0F - (float) Math.exp(-frameTime * 16.0F));
        if (Math.abs(target - value) < 0.003F) {
            value = target;
        }
        fades.put(key, value);
        return value;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int alpha(int color, float by) {
        return Math.round((color >>> 24) * clamp(by, 0.0F, 1.0F)) << 24 | color & 0xFFFFFF;
    }

    /** Lightens theme colors that would disappear on the dark panel. */
    private static int readable(int color) {
        float luma = Theme.luma(color);
        return luma < 0.45F ? Theme.mix(color, 0xFFFFFF, (0.45F - luma) / (1.0F - luma)) : color;
    }

    private int onAccent() {
        return 0xFF121218;
    }

    private Glyphs glyphs(float size, boolean bold) {
        int pixels = Math.max(px(size), 6);
        String key = "font" + pixels + bold;
        Glyphs font = glyphs.get(key);
        if (font == null) {
            font = new Glyphs(host, bold ? semiBold : medium, key, pixels);
            glyphs.put(key, font);
        }
        return font;
    }

    private void text(String text, float x, float centerY, float size, boolean bold, int color) {
        if (modern) {
            glyphs(size, bold).draw(host, text, x * unit, centerY * unit, color);
        } else {
            host.minecraftText(text, px(x), px(centerY) - px(4), Math.round(unit), color);
        }
    }

    private float textWidth(String text, float size, boolean bold) {
        return modern ? glyphs(size, bold).width(text) / unit : host.minecraftTextWidth(text);
    }

    private void centered(String text, float centerX, float centerY, float size, boolean bold, int color) {
        text(text, centerX - textWidth(text, size, bold) / 2, centerY, size, bold, color);
    }

    private String fit(String text, float room, float size, boolean bold) {
        if (textWidth(text, size, bold) <= room) {
            return text;
        }
        while (!text.isEmpty() && textWidth(text + "...", size, bold) > room) {
            text = text.substring(0, text.length() - 1);
        }
        return text.trim() + "...";
    }

    private void outline(float x, float y, float w, float h, int color) {
        int x0 = px(x), y0 = px(y), x1 = px(x + w), y1 = px(y + h), t = Math.max(px(1), 1);
        host.rect(x0, y0, x1 - x0, t, color);
        host.rect(x0, y1 - t, x1 - x0, t, color);
        host.rect(x0, y0 + t, t, y1 - y0 - t * 2, color);
        host.rect(x1 - t, y0 + t, t, y1 - y0 - t * 2, color);
    }

    private void cross(float centerX, float centerY, int color) {
        if (!modern) {
            centered("x", centerX, centerY, 0, false, color);
            return;
        }
        int size = Math.max(px(9), 5);
        String key = "cross" + size;
        if (shapes.put(key, true) == null) {
            int[] pixels = new int[size * size];
            float thick = Math.max(unit * 0.85F, 0.7F);
            for (int i = 0; i < pixels.length; i++) {
                float dx = i % size - (size - 1) / 2.0F;
                float dy = i / size - (size - 1) / 2.0F;
                float distance = Math.min(Math.abs(dx - dy), Math.abs(dx + dy)) * 0.7071F;
                pixels[i] = Math.round(clamp(thick - distance + 0.5F, 0.0F, 1.0F) * 255.0F) << 24 | 0xFFFFFF;
            }
            host.texture(key, size, size, pixels);
        }
        host.image(key, px(centerX) - size / 2, px(centerY) - size / 2, size, size, 0, 0, size, size, color);
    }

    /** A five-pointed star, or only its edge. */
    private void starShape(float centerX, float centerY, boolean filled, int color) {
        int size = Math.max(px(modern ? 14 : 9), 7);
        String key = "star" + size + filled;
        if (shapes.put(key, true) == null) {
            int[] pixels = new int[size * size];
            float middle = size / 2.0F;
            float edge = Math.max(size * 0.09F, 0.9F);
            for (int i = 0; i < pixels.length; i++) {
                float cover = 0.0F;
                for (int sample = 0; sample < 16; sample++) {
                    float dx = i % size + (sample % 4 + 0.5F) / 4 - middle;
                    float dy = i / size + (sample / 4 + 0.5F) / 4 - middle * 1.05F;
                    float depth = starDepth(dx, dy, middle);
                    if (depth >= 0.0F && (filled || depth < edge)) {
                        cover += 1 / 16.0F;
                    }
                }
                pixels[i] = Math.round(cover * 255.0F) << 24 | 0xFFFFFF;
            }
            host.texture(key, size, size, pixels);
        }
        host.image(key, Math.round(centerX * unit - size / 2.0F), Math.round(centerY * unit - size / 2.0F), size, size, 0, 0, size, size, color);
    }

    /** Distance from a point inside the star to its edge; negative outside. The first tip points up. */
    private static float starDepth(float dx, float dy, float radius) {
        double fifth = Math.PI * 2 / 5;
        double angle = Math.atan2(dx, -dy);
        // Folded onto half of one arm: from the tip at 0 to the notch at 36 degrees.
        angle = Math.abs(angle - Math.round(angle / fifth) * fifth);
        double distance = Math.sqrt(dx * dx + dy * dy);
        double px = distance * Math.cos(angle), py = distance * Math.sin(angle);
        double nx = radius * 0.45 * Math.cos(fifth / 2), ny = radius * 0.45 * Math.sin(fifth / 2);
        double ex = nx - radius, ey = ny;
        return (float) ((ey * (radius - px) + ex * py) / Math.sqrt(ex * ex + ey * ey));
    }

    /** How much of a pixel lies inside a rounded rectangle, 0 to 255. */
    private static int coverage(int col, int row, int w, int h, float radius) {
        if (radius <= 0.0F) {
            return 255;
        }
        float dx = Math.max(Math.max(radius - (col + 0.5F), col + 0.5F - (w - radius)), 0.0F);
        float dy = Math.max(Math.max(radius - (row + 0.5F), row + 0.5F - (h - radius)), 0.0F);
        return Math.round(clamp(radius - (float) Math.sqrt(dx * dx + dy * dy) + 0.5F, 0.0F, 1.0F) * 255.0F);
    }

    /** A filled rounded rectangle. */
    private void box(float x, float y, float w, float h, float radius, int color) {
        int x0 = px(x), y0 = px(y), pw = px(x + w) - x0, ph = px(y + h) - y0;
        int r = Math.min(px(radius), Math.min(pw, ph) / 2);
        if (!modern || r < 1) {
            host.rect(x0, y0, pw, ph, color);
            return;
        }
        String key = "disc" + r;
        if (shapes.put(key, true) == null) {
            int[] pixels = new int[r * r * 4];
            for (int i = 0; i < pixels.length; i++) {
                pixels[i] = coverage(i % (r * 2), i / (r * 2), r * 2, r * 2, r) << 24 | 0xFFFFFF;
            }
            host.texture(key, r * 2, r * 2, pixels);
        }
        corners(key, x0, y0, pw, ph, r, color);
        if (pw > r * 2) {
            host.rect(x0 + r, y0, pw - r * 2, ph, color);
        }
        if (ph > r * 2) {
            host.rect(x0, y0 + r, r, ph - r * 2, color);
            host.rect(x0 + pw - r, y0 + r, r, ph - r * 2, color);
        }
    }

    /** The one-pixel edge of a rounded rectangle. */
    private void ring(float x, float y, float w, float h, float radius, int color) {
        int x0 = px(x), y0 = px(y), pw = px(x + w) - x0, ph = px(y + h) - y0;
        int r = Math.min(px(radius), Math.min(pw, ph) / 2);
        int t = Math.max(Math.round(unit * 0.8F), 1);
        if (r < 1) {
            return;
        }
        String key = "ring" + r + "-" + t;
        if (shapes.put(key, true) == null) {
            int side = r * 2;
            int[] pixels = new int[side * side];
            for (int i = 0; i < pixels.length; i++) {
                int col = i % side, row = i / side;
                float dx = col + 0.5F - r, dy = row + 0.5F - r;
                float distance = (float) Math.sqrt(dx * dx + dy * dy);
                float cover = Math.min(clamp(r - distance + 0.5F, 0.0F, 1.0F), clamp(distance - (r - t) + 0.5F, 0.0F, 1.0F));
                pixels[i] = Math.round(cover * 255.0F) << 24 | 0xFFFFFF;
            }
            host.texture(key, side, side, pixels);
        }
        corners(key, x0, y0, pw, ph, r, color);
        if (pw > r * 2) {
            host.rect(x0 + r, y0, pw - r * 2, t, color);
            host.rect(x0 + r, y0 + ph - t, pw - r * 2, t, color);
        }
        if (ph > r * 2) {
            host.rect(x0, y0 + r, t, ph - r * 2, color);
            host.rect(x0 + pw - t, y0 + r, t, ph - r * 2, color);
        }
    }

    private void corners(String key, int x, int y, int w, int h, int r, int color) {
        host.image(key, x, y, r, r, 0, 0, r, r, color);
        host.image(key, x + w - r, y, r, r, r, 0, r, r, color);
        host.image(key, x, y + h - r, r, r, 0, r, r, r, color);
        host.image(key, x + w - r, y + h - r, r, r, r, r, r, r, color);
    }

    /** A soft shadow outside a rounded rectangle. */
    private void shadow(float x, float y, float w, float h, float radius, float spread) {
        int s = px(spread);
        int r = px(radius);
        int c = s + r;
        int x0 = px(x) - s, y0 = px(y) - s, pw = px(x + w) - px(x) + s * 2, ph = px(y + h) - px(y) + s * 2;
        String key = "shadow" + s + "-" + r;
        // The middle column and row are stretched along the edges.
        int side = c * 2 + 1;
        if (shapes.put(key, true) == null) {
            int[] pixels = new int[side * side];
            for (int i = 0; i < pixels.length; i++) {
                int dx = Math.abs(i % side - c);
                int dy = Math.abs(i / side - c);
                float out = clamp(1.0F - ((float) Math.sqrt(dx * dx + dy * dy) - r) / s, 0.0F, 1.0F);
                pixels[i] = Math.round(out * out * 110.0F) << 24;
            }
            host.texture(key, side, side, pixels);
        }
        int mw = pw - c * 2, mh = ph - c * 2;
        host.image(key, x0, y0, c, c, 0, 0, c, c, WHITE);
        host.image(key, x0 + pw - c, y0, c, c, c + 1, 0, c, c, WHITE);
        host.image(key, x0, y0 + ph - c, c, c, 0, c + 1, c, c, WHITE);
        host.image(key, x0 + pw - c, y0 + ph - c, c, c, c + 1, c + 1, c, c, WHITE);
        host.image(key, x0 + c, y0, mw, c, c, 0, 1, c, WHITE);
        host.image(key, x0 + c, y0 + ph - c, mw, c, c, c + 1, 1, c, WHITE);
        host.image(key, x0, y0 + c, c, mh, 0, c, c, 1, WHITE);
        host.image(key, x0 + pw - c, y0 + c, c, mh, c + 1, c, c, 1, WHITE);
        host.image(key, x0 + c, y0 + c, mw, mh, c, c, 1, 1, WHITE);
    }
}
